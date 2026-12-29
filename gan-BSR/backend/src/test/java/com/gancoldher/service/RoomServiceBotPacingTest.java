package com.gancoldher.service;

import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gancoldher.engine.ColdherEngine;
import com.gancoldher.engine.GameState;
import com.gancoldher.entity.ChRoom;
import com.gancoldher.mapper.ChRoomMapper;
import com.gansys.realtime.RealtimePublisher;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RoomServiceBotPacingTest {

    @Test
    @SuppressWarnings("unchecked")
    void botStepsAreBroadcastAsSeparateSnapshotsUntilFinished() throws Exception {
        ChRoomMapper mapper = mock(ChRoomMapper.class);
        when(mapper.selectCount(any())).thenReturn(0L);
        when(mapper.insert(any(ChRoom.class))).thenReturn(1);
        when(mapper.update(isNull(), any(UpdateWrapper.class))).thenReturn(1);

        List<Map<String, Object>> signals = Collections.synchronizedList(new ArrayList<>());
        List<String> destinations = Collections.synchronizedList(new ArrayList<>());
        RealtimePublisher publisher = new RealtimePublisher() {
            @Override
            public void send(String destination, Object payload) {
                destinations.add(destination);
                signals.add(new LinkedHashMap<>((Map<String, Object>) payload));
            }

            @Override
            public void sendToUser(Long userId, String destination, Object payload) {
                // 本测试只关心房间广播。
            }
        };

        RoomService service = new RoomService(
                mapper, new ObjectMapper(), new ColdherEngine(), publisher, 20L);
        try {
            Map<String, Object> created = service.createRoom(1L, "房主", 4);
            String code = String.valueOf(created.get("code"));
            for (int i = 0; i < 3; i++) {
                service.addBot(code, 1L);
            }

            Field cacheField = RoomService.class.getDeclaredField("cache");
            cacheField.setAccessible(true);
            GameState state = ((Map<String, GameState>) cacheField.get(service)).get(code);
            state.getPlayers().forEach(player -> player.setBot(true));

            signals.clear();
            destinations.clear();
            Map<String, Object> started = service.start(code, 1L);
            int initialVersion = ((Number) started.get("version")).intValue();
            assertEquals("playing", started.get("status"), "开局请求本身只应返回初始牌局");

            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(12);
            while (!GameState.FINISHED.equals(state.getStatus()) && System.nanoTime() < deadline) {
                Thread.sleep(20);
            }
            assertEquals(GameState.FINISHED, state.getStatus(), "逐步推进最终应完成整局");

            List<Map<String, Object>> snapshot;
            do {
                Thread.sleep(10);
                synchronized (signals) {
                    snapshot = new ArrayList<>(signals);
                }
            } while ((snapshot.isEmpty() || !"FINISHED".equals(snapshot.get(snapshot.size() - 1).get("status")))
                    && System.nanoTime() < deadline);

            assertTrue(snapshot.size() >= 3, "开局之外至少应有多个 AI 步骤的独立广播");
            int previousVersion = -1;
            for (int i = 0; i < snapshot.size(); i++) {
                Map<String, Object> signal = snapshot.get(i);
                assertEquals("ROOM_UPDATED", signal.get("type"));
                assertEquals(code, signal.get("code"));
                assertEquals("/topic/coldher/" + code, destinations.get(i));
                int version = ((Number) signal.get("version")).intValue();
                assertTrue(version > previousVersion, "每次广播都应是严格递增的新快照，实际序列="
                        + snapshot.stream().map(s -> s.get("version") + "/" + s.get("status")).toList());
                previousVersion = version;
            }
            assertEquals(initialVersion, ((Number) snapshot.get(0).get("version")).intValue());
            assertEquals("FINISHED", snapshot.get(snapshot.size() - 1).get("status"));
            assertTrue(previousVersion > initialVersion);
        } finally {
            service.shutdownBotScheduler();
        }
    }
}
