package com.gancoldher.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gancoldher.common.BusinessException;
import com.gancoldher.dto.RoomDtos.ActionRequest;
import com.gancoldher.dto.RoomDtos.PromptRequest;
import com.gancoldher.engine.ColdherEngine;
import com.gancoldher.engine.GameState;
import com.gancoldher.engine.GameState.CardInstance;
import com.gancoldher.engine.GameState.HarmonyCard;
import com.gancoldher.engine.GameState.Note;
import com.gancoldher.engine.GameState.PlayerState;
import com.gancoldher.engine.GameState.Prompt;
import com.gancoldher.entity.ChRoom;
import com.gancoldher.mapper.ChRoomMapper;
import com.gansys.realtime.RealtimePublisher;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 房间生命周期、MySQL 持久化、按玩家过滤的视图与实时信号广播。
 *
 * <p>单实例部署：每房一把 JVM 锁串行化操作；权威状态同时写入 ch_room.state_json，
 * 进程重启后从数据库恢复，前端只需带上登录 Cookie 重新订阅。
 */
@Service
@Slf4j
public class RoomService {

    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final String[] BOT_NAMES = {"白鸦", "灰雀", "霜铃", "露草", "夜昙", "暮鸦"};
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final ChRoomMapper roomMapper;
    private final ObjectMapper objectMapper;
    private final ColdherEngine engine;
    private final RealtimePublisher realtimePublisher;

    private final Map<String, GameState> cache = new ConcurrentHashMap<>();
    private final Map<String, ReentrantLock> locks = new ConcurrentHashMap<>();
    private final ScheduledExecutorService botScheduler = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "coldher-bot-pacer");
        thread.setDaemon(true);
        return thread;
    });
    private final Map<String, ScheduledFuture<?>> botTimers = new ConcurrentHashMap<>();
    private final Map<String, Long> botTimerTokens = new ConcurrentHashMap<>();
    private final AtomicLong botTimerSequence = new AtomicLong();
    private final long botStepDelayMs;

    public RoomService(ChRoomMapper roomMapper,
                       ObjectMapper objectMapper,
                       ColdherEngine engine,
                       RealtimePublisher realtimePublisher,
                       @Value("${coldher.bot-step-delay-ms:1400}") long botStepDelayMs) {
        this.roomMapper = roomMapper;
        this.objectMapper = objectMapper;
        this.engine = engine;
        this.realtimePublisher = realtimePublisher;
        this.botStepDelayMs = Math.max(0L, botStepDelayMs);
    }

    // ==================== 房间操作 ====================

    public Map<String, Object> createRoom(long userId, String username, int seats) {
        if (seats < ColdherEngine.MIN_SEATS || seats > ColdherEngine.MAX_SEATS) {
            throw new BusinessException("玩家人数必须为 3–6 人");
        }
        String code = generateCode();
        GameState state = engine.createLobby(seats, userId, cleanUsername(username, userId));
        LocalDateTime now = LocalDateTime.now();
        ChRoom row = new ChRoom();
        row.setRoomCode(code);
        row.setHostId(state.getHostId());
        row.setStatus(state.getStatus());
        row.setStateJson(serialize(state));
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        roomMapper.insert(row);
        cache.put(code, state);
        return buildView(code, state, userId);
    }

    public Map<String, Object> joinRoom(String rawCode, long userId, String username) {
        String code = normalizeCode(rawCode);
        return withLock(code, () -> {
            GameState state = load(code);
            PlayerState existing = engine.playerById(state, userId);
            if (existing != null) {
                return buildView(code, state, userId);
            }
            if (!GameState.WAITING.equals(state.getStatus())) {
                throw new BusinessException("这桌已经开局了，无法中途入座");
            }
            engine.addHuman(state, userId, cleanUsername(username, userId));
            persist(code, state);
            broadcast(code, state);
            return buildView(code, state, userId);
        });
    }

    public Map<String, Object> getView(String rawCode, long userId) {
        String code = normalizeCode(rawCode);
        return withLock(code, () -> {
            GameState state = load(code);
            if (engine.playerById(state, userId) == null) {
                throw new BusinessException("你不在这个房间中，或登录的账号与入座时不同");
            }
            // 服务重启或上一轮定时任务丢失时，由任意一次视图拉取恢复 AI 的推进。
            scheduleBotStepLocked(code, state);
            return buildView(code, state, userId);
        });
    }

    public Map<String, Object> addBot(String rawCode, long userId) {
        String code = normalizeCode(rawCode);
        return withLock(code, () -> {
            GameState state = load(code);
            requireHost(state, userId);
            if (!GameState.WAITING.equals(state.getStatus())) {
                throw new BusinessException("牌局已经开始，不能再补入 AI");
            }
            long nextId = -1000L - state.getSeats();
            // 若旧机器人已被移除，可用占位 id 先寻找名字；引擎会按空位重新分配固定 id。
            String botName = nextBotName(state);
            engine.addBot(state, botName);
            persist(code, state);
            broadcast(code, state);
            return buildView(code, state, userId);
        });
    }

    public Map<String, Object> removeBot(String rawCode, long userId, long botId) {
        String code = normalizeCode(rawCode);
        return withLock(code, () -> {
            GameState state = load(code);
            requireHost(state, userId);
            if (!GameState.WAITING.equals(state.getStatus())) {
                throw new BusinessException("牌局已经开始，不能移除 AI");
            }
            PlayerState bot = engine.playerById(state, botId);
            if (bot == null || !bot.isBot()) {
                throw new BusinessException("找不到这名 AI 玩家");
            }
            engine.removePlayer(state, botId);
            persist(code, state);
            broadcast(code, state);
            return buildView(code, state, userId);
        });
    }

    public Map<String, Object> start(String rawCode, long userId) {
        String code = normalizeCode(rawCode);
        return withLock(code, () -> {
            GameState state = load(code);
            requireHost(state, userId);
            engine.start(state, ThreadLocalRandom.current());
            persist(code, state);
            broadcast(code, state);
            resetBotStepLocked(code, state);
            return buildView(code, state, userId);
        });
    }

    public Map<String, Object> rematch(String rawCode, long userId) {
        String code = normalizeCode(rawCode);
        return withLock(code, () -> {
            GameState state = load(code);
            requireHost(state, userId);
            engine.rematch(state, ThreadLocalRandom.current());
            persist(code, state);
            broadcast(code, state);
            resetBotStepLocked(code, state);
            return buildView(code, state, userId);
        });
    }

    public Map<String, Object> action(String rawCode, long userId, ActionRequest request) {
        String code = normalizeCode(rawCode);
        if (request == null) {
            throw new BusinessException("请求内容不能为空");
        }
        return withLock(code, () -> {
            GameState state = load(code);
            engine.action(state, userId, request.getCardId(), request.getAction(), request.getTargetId(),
                    ThreadLocalRandom.current());
            persist(code, state);
            broadcast(code, state);
            resetBotStepLocked(code, state);
            return buildView(code, state, userId);
        });
    }

    public Map<String, Object> answerPrompt(String rawCode, long userId, PromptRequest request) {
        String code = normalizeCode(rawCode);
        if (request == null) {
            throw new BusinessException("请求内容不能为空");
        }
        return withLock(code, () -> {
            GameState state = load(code);
            engine.submitPrompt(state, userId, request.getPromptId(), request.getAnswer(), ThreadLocalRandom.current());
            persist(code, state);
            broadcast(code, state);
            resetBotStepLocked(code, state);
            return buildView(code, state, userId);
        });
    }

    /** 只清理由真人房主发起的等待中房间：移除自己的座位，其他真人仍在时移交房主。 */
    public void leaveRoom(String rawCode, long userId) {
        String code = normalizeCode(rawCode);
        withLock(code, () -> {
            GameState state = cache.get(code);
            if (state == null) {
                ChRoom row = findRow(code);
                if (row == null) {
                    return null;
                }
                state = deserialize(row.getStateJson());
            }
            if (!GameState.WAITING.equals(state.getStatus())) {
                return null;
            }
            PlayerState me = engine.playerById(state, userId);
            if (me == null || me.isBot()) {
                return null;
            }
            engine.removePlayer(state, userId);
            boolean anyHuman = state.getPlayers().stream().anyMatch(p -> !p.isBot());
            if (!anyHuman) {
                roomMapper.delete(new QueryWrapper<ChRoom>().eq("room_code", code));
                cache.remove(code);
                sendClosed(code);
            } else {
                persist(code, state);
                broadcast(code, state);
            }
            return null;
        });
    }

    // ==================== 个性化视图 ====================

    private Map<String, Object> buildView(String code, GameState state, long userId) {
        PlayerState me = engine.playerById(state, userId);
        boolean waiting = GameState.WAITING.equals(state.getStatus());
        boolean playing = GameState.PLAYING.equals(state.getStatus());
        boolean finished = GameState.FINISHED.equals(state.getStatus());
        PlayerState current = engine.currentPlayer(state);
        Prompt myPrompt = state.getPrompts().stream()
                .filter(p -> p.getPlayerId() == userId)
                .findFirst()
                .orElse(null);

        Map<String, Object> view = new LinkedHashMap<>();
        view.put("code", code);
        view.put("version", state.getVersion());
        view.put("status", state.getStatus().toLowerCase());
        view.put("seats", state.getSeats());
        view.put("target", ColdherEngine.targetFor(state.getSeats()));
        view.put("hostId", state.getHostId());
        view.put("serverTime", System.currentTimeMillis());
        view.put("round", state.getRound());
        view.put("you", me == null ? Map.of() : Map.of(
                "id", me.getId(), "name", me.getName(), "isHost", state.getHostId() == me.getId()));
        view.put("isHost", state.getHostId() == userId);

        List<Map<String, Object>> players = new ArrayList<>();
        for (PlayerState p : state.getPlayers().stream()
                .sorted(Comparator.comparingInt(PlayerState::getSeat)).toList()) {
            Map<String, Object> pv = new LinkedHashMap<>();
            pv.put("id", p.getId());
            pv.put("name", p.getName());
            pv.put("seat", p.getSeat());
            pv.put("isBot", p.isBot());
            pv.put("isHost", p.getId() == state.getHostId());
            pv.put("isYou", p.getId() == userId);
            pv.put("handCount", p.getHand().size());
            pv.put("locked", p.isLocked());
            pv.put("isCurrent", playing && current != null && current.getId() == p.getId());
            pv.put("played", p.getPlayed().stream().map(engine::cardInfo).toList());
            pv.put("suspicionCount", p.getSuspicion().size());
            if (p.getId() == userId) {
                pv.put("hand", p.getHand().stream().map(engine::cardInfo).toList());
            }
            players.add(pv);
        }
        view.put("players", players);

        boolean canAct = playing && me != null && current != null && current.getId() == userId
                && !me.isLocked() && state.getPrompts().isEmpty() && state.getFlow() == null;
        view.put("currentPlayerId", playing && current != null ? current.getId() : null);
        view.put("canAct", canAct);
        view.put("canStart", waiting && state.getHostId() == userId && state.getPlayers().size() == state.getSeats());
        view.put("canAddBot", waiting && state.getHostId() == userId && state.getPlayers().size() < state.getSeats());
        view.put("prompt", myPrompt == null ? null : promptView(myPrompt));
        view.put("waitingForOthers", state.getFlow() != null && myPrompt == null);
        view.put("waitingText", waitingText(state, myPrompt));
        view.put("harmonyCount", state.getHarmony().size());
        view.put("harmony", state.getHarmony().stream().map(this::harmonyBackView).toList());
        view.put("logs", state.getLogs());
        view.put("notes", me == null ? List.of() : me.getNotes().stream().map(this::noteView).toList());
        view.put("result", finished && state.getResult() != null ? state.getResult() : null);
        return view;
    }

    private Map<String, Object> promptView(Prompt prompt) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", prompt.getId());
        m.put("kind", prompt.getKind());
        m.put("title", prompt.getTitle());
        m.put("text", prompt.getText());
        m.put("data", prompt.getData());
        return m;
    }

    private String waitingText(GameState state, Prompt myPrompt) {
        if (myPrompt != null) {
            return "轮到你完成一项私密选择";
        }
        if (state.getFlow() != null) {
            return "等待其他玩家完成私密选择……";
        }
        if (!GameState.PLAYING.equals(state.getStatus())) {
            return null;
        }
        PlayerState current = engine.currentPlayer(state);
        if (current == null) {
            return null;
        }
        return current.isBot() ? "夜幕正在流转……" : "等待「" + current.getName() + "」行动……";
    }

    private Map<String, Object> harmonyBackView(HarmonyCard hc) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ownerName", hc.getOwnerName());
        m.put("ownerSeat", hc.getOwnerSeat());
        return m;
    }

    private Map<String, Object> noteView(Note note) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("seq", note.getSeq());
        m.put("round", note.getRound());
        m.put("text", note.getText());
        return m;
    }

    // ==================== Bot 逐步推进 ====================

    /**
     * 真人操作完成后，取消上一段尚未执行的 AI 等待，并重新开始计时。
     * 这样每次轮到 AI 时，玩家至少有一整个间隔看清自己刚刚打出的牌与当前局势。
     * 必须在房间锁内调用。
     */
    private void resetBotStepLocked(String code, GameState state) {
        clearBotStepLocked(code);
        scheduleBotStepLocked(code, state);
    }

    private void clearBotStepLocked(String code) {
        botTimerTokens.remove(code);
        ScheduledFuture<?> pending = botTimers.remove(code);
        if (pending != null) {
            pending.cancel(false);
        }
    }

    /**
     * 只保证房间有一个待执行的 AI 步骤定时器。已有一个仍在等待的定时器时直接复用；
     * 服务重启后没有定时器，可由任意一次 getView 重新安排。必须在房间锁内调用。
     */
    private void scheduleBotStepLocked(String code, GameState state) {
        if (botScheduler.isShutdown()) {
            return;
        }
        if (!GameState.PLAYING.equals(state.getStatus()) || !engine.hasPendingBotStep(state)) {
            clearBotStepLocked(code);
            return;
        }
        Long token = botTimerTokens.get(code);
        ScheduledFuture<?> current = botTimers.get(code);
        if (token != null && current != null && !current.isDone() && !current.isCancelled()) {
            return;
        }

        long nextToken = botTimerSequence.incrementAndGet();
        clearBotStepLocked(code);
        botTimerTokens.put(code, nextToken);
        try {
            ScheduledFuture<?> future = botScheduler.schedule(
                    () -> runBotStep(code, nextToken), botStepDelayMs, TimeUnit.MILLISECONDS);
            botTimers.put(code, future);
        } catch (RejectedExecutionException e) {
            botTimerTokens.remove(code, nextToken);
            log.warn("AI 定时器提交失败 code={} err={}", code, e.getMessage());
        }
    }

    /**
     * 定时执行一个 AI 步骤并持久化、广播，然后安排下一步。
     * 用 token 丢弃被真人新操作或下一轮计时替换掉的旧任务，避免重复推进。
     */
    private void runBotStep(String code, long token) {
        withLock(code, () -> {
            Long activeToken = botTimerTokens.get(code);
            if (activeToken == null || activeToken.longValue() != token) {
                return null;
            }
            botTimerTokens.remove(code);
            botTimers.remove(code);
            try {
                GameState state = load(code);
                if (GameState.PLAYING.equals(state.getStatus()) && engine.hasPendingBotStep(state)) {
                    boolean changed = engine.driveOneBotStep(state, ThreadLocalRandom.current());
                    if (changed) {
                        persist(code, state);
                        broadcast(code, state);
                    }
                }
                scheduleBotStepLocked(code, state);
            } catch (RuntimeException e) {
                // 失败时不再自动重排，避免数据库持续异常时陷入重试风暴；
                // 前端下一次轮询 getView 时会从未出错的状态重新安排 AI。
                log.error("AI 推进一步失败 code={} token={} err={}", code, token, e.getMessage(), e);
            }
            return null;
        });
    }

    @PreDestroy
    public void shutdownBotScheduler() {
        botTimerTokens.clear();
        botTimers.values().forEach(future -> future.cancel(false));
        botTimers.clear();
        botScheduler.shutdownNow();
    }

    // ==================== 持久化 / 缓存 / 锁 ====================

    private GameState load(String code) {
        GameState cached = cache.get(code);
        if (cached != null) {
            return cached;
        }
        ChRoom row = findRow(code);
        if (row == null) {
            throw new BusinessException("房间不存在，可能已被房主解散");
        }
        GameState state = deserialize(row.getStateJson());
        cache.put(code, state);
        return state;
    }

    private ChRoom findRow(String code) {
        return roomMapper.selectOne(new QueryWrapper<ChRoom>().eq("room_code", code).last("LIMIT 1"));
    }

    private void persist(String code, GameState state) {
        String json = serialize(state);
        UpdateWrapper<ChRoom> update = new UpdateWrapper<ChRoom>()
                .eq("room_code", code)
                .set("host_id", state.getHostId())
                .set("status", state.getStatus())
                .set("state_json", json)
                .set("updated_at", LocalDateTime.now());
        int rows = roomMapper.update(null, update);
        if (rows <= 0) {
            throw new BusinessException("房间保存失败，请重试");
        }
        cache.put(code, state);
    }

    private String serialize(GameState state) {
        try {
            return objectMapper.writeValueAsString(state);
        } catch (Exception e) {
            throw new BusinessException(500, "牌局状态序列化失败");
        }
    }

    private GameState deserialize(String json) {
        try {
            return objectMapper.readValue(json, GameState.class);
        } catch (Exception e) {
            throw new BusinessException(500, "牌局状态读取失败");
        }
    }

    private <T> T withLock(String code, java.util.function.Supplier<T> action) {
        ReentrantLock lock = locks.computeIfAbsent(code, k -> new ReentrantLock());
        lock.lock();
        try {
            return action.get();
        } finally {
            lock.unlock();
        }
    }

    private String generateCode() {
        for (int attempt = 0; attempt < 20; attempt++) {
            StringBuilder sb = new StringBuilder(4);
            for (int i = 0; i < 4; i++) {
                sb.append(CODE_CHARS.charAt(SECURE_RANDOM.nextInt(CODE_CHARS.length())));
            }
            String code = sb.toString();
            Long count = roomMapper.selectCount(new QueryWrapper<ChRoom>().eq("room_code", code));
            if (count == null || count == 0) {
                return code;
            }
        }
        throw new BusinessException("房间号生成失败，请稍后再试");
    }

    private String normalizeCode(String raw) {
        String code = raw == null ? "" : raw.trim().toUpperCase();
        if (code.isEmpty() || code.length() > 16) {
            throw new BusinessException("请输入有效的房间号");
        }
        return code;
    }

    private void requireHost(GameState state, long userId) {
        if (state.getHostId() != userId) {
            throw new BusinessException("只有房主可以进行这个操作");
        }
    }

    private String cleanUsername(String username, long userId) {
        String name = username == null ? "" : username.trim();
        if (name.isEmpty()) {
            name = "旅人" + (Math.abs(userId) % 1000);
        }
        return name.length() > 20 ? name.substring(0, 20) : name;
    }

    private String nextBotName(GameState state) {
        for (String candidate : BOT_NAMES) {
            boolean used = state.getPlayers().stream().anyMatch(p -> p.getName().equals(candidate));
            if (!used) {
                return candidate;
            }
        }
        return "夜行者";
    }

    private void broadcast(String code, GameState state) {
        try {
            Map<String, Object> signal = new LinkedHashMap<>();
            signal.put("type", "ROOM_UPDATED");
            signal.put("code", code);
            signal.put("version", state.getVersion());
            signal.put("status", state.getStatus());
            realtimePublisher.send("/topic/coldher/" + code, signal);
        } catch (RuntimeException e) {
            // 实时推送只是刷新提示；前端还有轮询兜底，不能因推送失败回滚已成功的游戏动作。
            log.warn("实时广播失败 code={} err={}", code, e.getMessage());
        }
    }

    private void sendClosed(String code) {
        try {
            Map<String, Object> signal = new LinkedHashMap<>();
            signal.put("type", "ROOM_CLOSED");
            signal.put("code", code);
            realtimePublisher.send("/topic/coldher/" + code, signal);
        } catch (RuntimeException e) {
            log.warn("房间关闭广播失败 code={} err={}", code, e.getMessage());
        }
    }
}
