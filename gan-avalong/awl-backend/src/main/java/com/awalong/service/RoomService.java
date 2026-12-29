package com.awalong.service;

import com.awalong.common.BusinessException;
import com.awalong.dto.PlayerVO;
import com.awalong.dto.RoomVO;
import com.awalong.entity.Room;
import com.awalong.entity.RoomPlayer;
import com.awalong.game.GameRule;
import com.awalong.mapper.RoomMapper;
import com.awalong.mapper.RoomPlayerMapper;
import com.gansys.auth.SysAuthService;
import com.awalong.ws.WsMessageService;
import com.awalong.ws.message.GameMessage;
import com.awalong.ws.message.MessageType;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 房间业务逻辑。
 *
 * <p>用户身份已统一走 sys（ganlive users + 会话）；此处不再信任客户端 userId，
 * 而是由 controller 从会话解析后传入。显示名（nickname 字段）复用 ganlive username。</p>
 */
@Service
public class RoomService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final RoomMapper roomMapper;
    private final RoomPlayerMapper roomPlayerMapper;
    private final SysAuthService sysAuthService;
    private final WsMessageService wsMessageService;

    /** roomCode -> 锁对象 */
    private final ConcurrentHashMap<String, Object> locks = new ConcurrentHashMap<>();

    public RoomService(RoomMapper roomMapper, RoomPlayerMapper roomPlayerMapper,
                       SysAuthService sysAuthService, WsMessageService wsMessageService) {
        this.roomMapper = roomMapper;
        this.roomPlayerMapper = roomPlayerMapper;
        this.sysAuthService = sysAuthService;
        this.wsMessageService = wsMessageService;
    }

    /** 创建房间，房主自动入座 seat=0 */
    public RoomVO create(Long hostId, Integer maxPlayers) {
        if (hostId == null) {
            throw new BusinessException("房主不能为空");
        }
        int max = maxPlayers == null ? GameRule.MAX_PLAYERS : maxPlayers;
        if (max < GameRule.MIN_PLAYERS || max > GameRule.MAX_PLAYERS) {
            throw new BusinessException("最大人数必须在 5~10 之间");
        }

        Room room = new Room();
        room.setRoomCode(generateRoomCode());
        room.setHostId(hostId);
        room.setStatus(Room.STATUS_WAITING);
        room.setPlayerCount(0);
        room.setMaxPlayers(max);
        room.setCreatedAt(LocalDateTime.now());
        room.setUpdatedAt(LocalDateTime.now());
        roomMapper.insert(room);

        addPlayer(room, hostId);
        return buildRoomVO(room);
    }

    /** 通过房间码加入 */
    public RoomVO join(Long userId, String roomCode) {
        if (userId == null) {
            throw new BusinessException("用户不能为空");
        }
        Room room = findByCode(roomCode);
        Object lock = locks.computeIfAbsent(room.getRoomCode(), k -> new Object());
        synchronized (lock) {
            room = findByCode(roomCode);
            if (room.getStatus() != Room.STATUS_WAITING) {
                throw new BusinessException("对局已开始或已结束，无法加入");
            }
            if (room.getPlayerCount() >= room.getMaxPlayers()) {
                throw new BusinessException("房间已满");
            }
            Long exists = roomPlayerMapper.selectCount(new LambdaQueryWrapper<RoomPlayer>()
                    .eq(RoomPlayer::getRoomId, room.getId())
                    .eq(RoomPlayer::getUserId, userId));
            if (exists > 0) {
                return buildRoomVO(room);
            }
            addPlayer(room, userId);
            RoomVO vo = buildRoomVO(room);
            broadcast(room, vo);
            return vo;
        }
    }

    /** 查询房间状态 */
    public RoomVO getByRoomCode(String roomCode) {
        Room room = findByCode(roomCode);
        return buildRoomVO(room);
    }

    /** 离开房间 */
    public RoomVO leave(Long userId, String roomCode) {
        Room room = findByCode(roomCode);
        Object lock = locks.computeIfAbsent(room.getRoomCode(), k -> new Object());
        synchronized (lock) {
            room = findByCode(roomCode);
            RoomPlayer player = roomPlayerMapper.selectOne(new LambdaQueryWrapper<RoomPlayer>()
                    .eq(RoomPlayer::getRoomId, room.getId())
                    .eq(RoomPlayer::getUserId, userId));
            if (player == null) {
                return buildRoomVO(room);
            }
            roomPlayerMapper.deleteById(player.getId());

            List<RoomPlayer> remaining = listPlayers(room.getId());
            if (remaining.isEmpty()) {
                roomMapper.deleteById(room.getId());
                RoomVO vo = buildRoomVO(room);
                vo.setStatus(Room.STATUS_FINISHED);
                broadcast(room, vo);
                return vo;
            }

            room.setPlayerCount(remaining.size());
            // 房主离开则转移给座位最小的剩余玩家
            if (userId.equals(room.getHostId())) {
                RoomPlayer newHost = remaining.stream().min(Comparator.comparing(RoomPlayer::getSeat)).orElse(null);
                room.setHostId(newHost != null ? newHost.getUserId() : null);
            }
            room.setUpdatedAt(LocalDateTime.now());
            roomMapper.updateById(room);

            RoomVO vo = buildRoomVO(room);
            broadcast(room, vo);
            return vo;
        }
    }

    /** 内部：给房间添加玩家（seat 取最小空闲座位），并更新人数 */
    private void addPlayer(Room room, Long userId) {
        List<RoomPlayer> players = listPlayers(room.getId());
        int seat = 0;
        List<Integer> occupied = players.stream().map(RoomPlayer::getSeat).toList();
        while (occupied.contains(seat)) {
            seat++;
        }
        RoomPlayer player = new RoomPlayer();
        player.setRoomId(room.getId());
        player.setUserId(userId);
        player.setSeat(seat);
        player.setCreatedAt(LocalDateTime.now());
        roomPlayerMapper.insert(player);

        room.setPlayerCount(players.size() + 1);
        room.setUpdatedAt(LocalDateTime.now());
        roomMapper.updateById(room);
    }

    private List<RoomPlayer> listPlayers(Long roomId) {
        return roomPlayerMapper.selectList(new LambdaQueryWrapper<RoomPlayer>()
                .eq(RoomPlayer::getRoomId, roomId)
                .orderByAsc(RoomPlayer::getSeat));
    }

    private Room findByCode(String roomCode) {
        if (roomCode == null || roomCode.isBlank()) {
            throw new BusinessException("房间码不能为空");
        }
        Room room = roomMapper.selectOne(new LambdaQueryWrapper<Room>()
                .eq(Room::getRoomCode, roomCode.toUpperCase().trim()));
        if (room == null) {
            throw new BusinessException(404, "房间不存在");
        }
        return room;
    }

    private RoomVO buildRoomVO(Room room) {
        RoomVO vo = new RoomVO();
        vo.setRoomId(room.getId());
        vo.setRoomCode(room.getRoomCode());
        vo.setHostId(room.getHostId());
        vo.setStatus(room.getStatus());
        vo.setPlayerCount(room.getPlayerCount());
        vo.setMaxPlayers(room.getMaxPlayers());

        List<PlayerVO> players = new ArrayList<>();
        for (RoomPlayer rp : listPlayers(room.getId())) {
            PlayerVO p = new PlayerVO();
            p.setUserId(rp.getUserId());
            p.setSeat(rp.getSeat());
            String name = sysAuthService.username(rp.getUserId());
            p.setNickname(name != null ? name : "未知");
            players.add(p);
        }
        vo.setPlayers(players);
        return vo;
    }

    private void broadcast(Room room, RoomVO vo) {
        wsMessageService.sendToRoom(room.getRoomCode(),
                new GameMessage(MessageType.ROOM_UPDATE, null, room.getRoomCode(), vo));
    }

    private String generateRoomCode() {
        for (int attempt = 0; attempt < 50; attempt++) {
            // 6 位纯数字房间码（100000~999999），首位不为 0
            String code = String.valueOf(100000 + RANDOM.nextInt(900000));
            Long count = roomMapper.selectCount(new LambdaQueryWrapper<Room>().eq(Room::getRoomCode, code));
            if (count == 0) {
                return code;
            }
        }
        throw new BusinessException("房间码生成失败，请重试");
    }
}
