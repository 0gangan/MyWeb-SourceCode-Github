package com.ganxiangqi.service;

import com.ganxiangqi.ai.AiLevel;
import com.ganxiangqi.common.BusinessException;
import com.ganxiangqi.dto.RoomPlayerVO;
import com.ganxiangqi.dto.RoomVO;
import com.ganxiangqi.model.RoomRecord;
import com.ganxiangqi.mapper.XqDataMapper;
import com.ganxiangqi.ws.GameMessage;
import com.ganxiangqi.ws.MessageType;
import com.ganxiangqi.ws.WsPublisher;
import com.gansys.auth.SysAuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 中国象棋房间：创建 / 凭 6 位房间码加入 / 离开。
 *
 * <p>固定两人：创建者（房主）执红，第二位玩家执黑。</p>
 */
@Service
@RequiredArgsConstructor
public class RoomService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int MAX_PLAYERS = 2;

    private final XqDataMapper mapper;
    private final SysAuthService sysAuthService;
    private final WsPublisher wsPublisher;
    private final XqLocks locks;

    /** 创建房间，房主自动入座红方 */
    public RoomVO create(Long hostId) {
        if (hostId == null) {
            throw new BusinessException("房主不能为空");
        }
        for (int attempt = 0; attempt < 20; attempt++) {
            String code = generateRoomCode();
            if (mapper.roomCodeExists(code)) {
                continue;
            }
            LocalDateTime now = LocalDateTime.now();
            RoomRecord draft = new RoomRecord(null, code, hostId, hostId, null,
                    RoomRecord.STATUS_WAITING, null, now, now);
            try {
                long id = mapper.insertRoom(draft);
                RoomRecord saved = new RoomRecord(id, code, hostId, hostId, null,
                        RoomRecord.STATUS_WAITING, null, now, now);
                return buildRoomVO(saved);
            } catch (DuplicateKeyException ignored) {
                // 极小概率与并发创建撞到同一个房间码，换一个重试
            }
        }
        throw new BusinessException("房间码生成失败，请重试");
    }

    /**
     * 创建人机对局房间：真实用户执红并自动入座，另一位棋手是服务端托管、使用负数占位 userId 的 AI。
     * 仍复用了普通房间的 6 位房间码，因此刷新/切设备后可以凭房间码找回同一盘棋。
     */
    public RoomVO createAi(Long hostId, String levelCode) {
        AiLevel level = AiLevel.resolve(levelCode);
        if (hostId == null) {
            throw new BusinessException("房主不能为空");
        }
        if (AiLevel.isAiId(hostId)) {
            throw new BusinessException("请使用真实账号发起人机对局");
        }
        for (int attempt = 0; attempt < 20; attempt++) {
            String code = generateRoomCode();
            if (mapper.roomCodeExists(code)) {
                continue;
            }
            LocalDateTime now = LocalDateTime.now();
            RoomRecord draft = new RoomRecord(null, code, hostId, hostId, level.getUserId(),
                    RoomRecord.STATUS_WAITING, null, now, now);
            try {
                long id = mapper.insertRoom(draft);
                RoomRecord saved = new RoomRecord(id, code, hostId, hostId, level.getUserId(),
                        RoomRecord.STATUS_WAITING, null, now, now);
                return buildRoomVO(saved);
            } catch (DuplicateKeyException ignored) {
                // 极小概率与并发创建撞到同一个房间码，换一个重试
            }
        }
        throw new BusinessException("房间码生成失败，请重试");
    }

    /** 凭房间码加入黑方座位（已在房间内时幂等返回） */
    public RoomVO join(Long userId, String roomCode) {
        if (userId == null) {
            throw new BusinessException("用户不能为空");
        }
        RoomRecord found = findByCode(roomCode);
        synchronized (locks.forRoom(found.id())) {
            RoomRecord room = requireRoom(found.id());
            if (room.status() != RoomRecord.STATUS_WAITING) {
                throw new BusinessException("对局已开始或已结束，无法加入");
            }
            if (userId.equals(room.redUserId()) || userId.equals(room.blackUserId())) {
                return buildRoomVO(room);
            }
            if (room.blackUserId() != null) {
                throw new BusinessException("房间已满");
            }
            RoomRecord updated = new RoomRecord(room.id(), room.roomCode(), room.hostId(), room.redUserId(),
                    userId, room.status(), room.gameId(), room.createdAt(), LocalDateTime.now());
            mapper.updateRoom(updated);
            RoomVO vo = buildRoomVO(updated);
            broadcastRoom(updated, vo);
            return vo;
        }
    }

    public RoomVO getByRoomCode(String roomCode) {
        return buildRoomVO(findByCode(roomCode));
    }

    /**
     * 离开房间。等待中可离开；对局进行中请使用认输；已结束房间保留棋谱。
     */
    public RoomVO leave(Long userId, String roomCode) {
        if (userId == null) {
            throw new BusinessException("用户不能为空");
        }
        RoomRecord found = findByCode(roomCode);
        synchronized (locks.forRoom(found.id())) {
            RoomRecord room = mapper.findRoomById(found.id());
            if (room == null) {
                return new RoomVO(found.id(), found.roomCode(), found.hostId(),
                        RoomRecord.STATUS_FINISHED, 0, MAX_PLAYERS, found.gameId(), List.of());
            }
            boolean isRed = userId.equals(room.redUserId());
            boolean isBlack = userId.equals(room.blackUserId());
            if (!isRed && !isBlack) {
                return buildRoomVO(room);
            }
            if (room.status() == RoomRecord.STATUS_PLAYING) {
                throw new BusinessException("对局进行中，请先认输");
            }
            if (room.status() == RoomRecord.STATUS_FINISHED) {
                return buildRoomVO(room);
            }

            LocalDateTime now = LocalDateTime.now();
            if (isRed && room.blackUserId() != null) {
                // 房主离开：黑方递补为房主并执红，房间可继续邀请新对手
                Long successor = room.blackUserId();
                RoomRecord updated = new RoomRecord(room.id(), room.roomCode(), successor, successor,
                        null, room.status(), room.gameId(), room.createdAt(), now);
                mapper.updateRoom(updated);
                RoomVO vo = buildRoomVO(updated);
                broadcastRoom(updated, vo);
                return vo;
            }
            if (isBlack) {
                RoomRecord updated = new RoomRecord(room.id(), room.roomCode(), room.hostId(), room.redUserId(),
                        null, room.status(), room.gameId(), room.createdAt(), now);
                mapper.updateRoom(updated);
                RoomVO vo = buildRoomVO(updated);
                broadcastRoom(updated, vo);
                return vo;
            }

            // 房间里只剩红方：删除空房间
            mapper.deleteRoom(room.id());
            RoomRecord gone = new RoomRecord(room.id(), room.roomCode(), null, null, null,
                    RoomRecord.STATUS_FINISHED, null, room.createdAt(), now);
            RoomVO vo = buildRoomVO(gone);
            broadcastRoom(gone, vo);
            return vo;
        }
    }

    public RoomRecord requireRoom(Long roomId) {
        RoomRecord room = mapper.findRoomById(roomId);
        if (room == null) {
            throw new BusinessException(404, "房间不存在");
        }
        return room;
    }

    public RoomRecord findByCode(String roomCode) {
        if (roomCode == null || roomCode.isBlank()) {
            throw new BusinessException("房间码不能为空");
        }
        RoomRecord room = mapper.findRoomByCode(roomCode.trim().toUpperCase());
        if (room == null) {
            throw new BusinessException(404, "房间不存在");
        }
        return room;
    }

    public RoomVO buildRoomVO(RoomRecord room) {
        List<RoomPlayerVO> players = new ArrayList<>();
        if (room.redUserId() != null) {
            players.add(buildPlayer(room.redUserId(), 0));
        }
        if (room.blackUserId() != null) {
            players.add(buildPlayer(room.blackUserId(), 1));
        }
        return new RoomVO(room.id(), room.roomCode(), room.hostId(), room.status(),
                players.size(), MAX_PLAYERS, room.gameId(), players);
    }

    private RoomPlayerVO buildPlayer(Long userId, int seat) {
        if (AiLevel.isAiId(userId)) {
            return new RoomPlayerVO(userId, AiLevel.displayNameForId(userId), seat);
        }
        String name = sysAuthService.username(userId);
        return new RoomPlayerVO(userId, name != null ? name : "未知", seat);
    }

    public void broadcastRoom(RoomRecord room) {
        broadcastRoom(room, buildRoomVO(room));
    }

    private void broadcastRoom(RoomRecord room, RoomVO vo) {
        wsPublisher.toRoom(room.roomCode(),
                new GameMessage(MessageType.ROOM_UPDATE, room.gameId(), room.roomCode(), vo));
    }

    private String generateRoomCode() {
        return String.valueOf(100000 + RANDOM.nextInt(900000));
    }
}
