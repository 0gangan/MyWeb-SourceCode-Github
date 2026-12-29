package com.awalong.service;

import com.awalong.common.BusinessException;
import com.awalong.dto.GameVO;
import com.awalong.dto.PlayerVO;
import com.awalong.dto.QuestRecordVO;
import com.awalong.entity.Game;
import com.awalong.entity.GameHistory;
import com.awalong.entity.Room;
import com.awalong.entity.RoomPlayer;
import com.awalong.game.Faction;
import com.awalong.game.GamePhase;
import com.awalong.game.GameRule;
import com.awalong.game.GameRuntime;
import com.awalong.game.QuestRecord;
import com.awalong.game.Role;
import com.awalong.game.SeatPlayer;
import com.awalong.mapper.GameHistoryMapper;
import com.awalong.mapper.GameMapper;
import com.awalong.mapper.RoomMapper;
import com.awalong.mapper.RoomPlayerMapper;
import com.gansys.auth.SysAuthService;
import com.awalong.ws.WsMessageService;
import com.awalong.ws.message.AssassinateRequest;
import com.awalong.ws.message.GameMessage;
import com.awalong.ws.message.MessageType;
import com.awalong.ws.message.ProposeRequest;
import com.awalong.ws.message.QuestVoteRequest;
import com.awalong.ws.message.VoteRequest;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 对局业务逻辑与状态机（后端权威）。
 *
 * <p>所有身份、投票、任务判定、刺杀结果均在此计算并广播；前端仅渲染。</p>
 */
@Service
public class GameService {

    private final GameMapper gameMapper;
    private final GameHistoryMapper gameHistoryMapper;
    private final RoomMapper roomMapper;
    private final RoomPlayerMapper roomPlayerMapper;
    private final SysAuthService sysAuthService;
    private final WsMessageService wsMessageService;

    /** gameId -> 运行时状态 */
    private final ConcurrentHashMap<Long, GameRuntime> runtimes = new ConcurrentHashMap<>();

    public GameService(GameMapper gameMapper, GameHistoryMapper gameHistoryMapper,
                       RoomMapper roomMapper, RoomPlayerMapper roomPlayerMapper,
                       SysAuthService sysAuthService, WsMessageService wsMessageService) {
        this.gameMapper = gameMapper;
        this.gameHistoryMapper = gameHistoryMapper;
        this.roomMapper = roomMapper;
        this.roomPlayerMapper = roomPlayerMapper;
        this.sysAuthService = sysAuthService;
        this.wsMessageService = wsMessageService;
    }

    // ==================== REST：开始 / 查询 ====================

    /** 房主开始对局：分配身份、进入提名阶段 */
    public GameVO start(Long roomId, Long hostId) {
        if (roomId == null) {
            throw new BusinessException("房间不能为空");
        }
        Room room = roomMapper.selectById(roomId);
        if (room == null) {
            throw new BusinessException(404, "房间不存在");
        }
        if (room.getStatus() != Room.STATUS_WAITING) {
            throw new BusinessException("对局已开始或已结束");
        }
        if (hostId == null || !hostId.equals(room.getHostId())) {
            throw new BusinessException("只有房主可以开始对局");
        }

        List<RoomPlayer> roomPlayers = roomPlayerMapper.selectList(
                new LambdaQueryWrapper<RoomPlayer>().eq(RoomPlayer::getRoomId, room.getId())
                        .orderByAsc(RoomPlayer::getSeat));
        int playerCount = roomPlayers.size();
        if (playerCount < GameRule.MIN_PLAYERS || playerCount > GameRule.MAX_PLAYERS) {
            throw new BusinessException("玩家数量必须在 5~10 之间才能开局");
        }

        // 随机分配角色
        List<Role> roles = new ArrayList<>(GameRule.roleComposition(playerCount));
        Collections.shuffle(roles);
        List<SeatPlayer> seatPlayers = new ArrayList<>();
        for (int i = 0; i < playerCount; i++) {
            RoomPlayer rp = roomPlayers.get(i);
            Role role = roles.get(i);
            rp.setRole(role.name());
            rp.setFaction(Faction.of(role).name());
            roomPlayerMapper.updateById(rp);

            String name = sysAuthService.username(rp.getUserId());
            seatPlayers.add(new SeatPlayer(rp.getSeat(), rp.getUserId(),
                    name != null ? name : "未知", role));
        }

        room.setStatus(Room.STATUS_PLAYING);
        room.setUpdatedAt(LocalDateTime.now());
        roomMapper.updateById(room);

        Game game = new Game();
        game.setRoomId(room.getId());
        game.setPhase(GamePhase.NIGHT.name());
        game.setRoundNo(1);
        game.setGoodWins(0);
        game.setEvilWins(0);
        game.setLeaderSeat(0);
        game.setCreatedAt(LocalDateTime.now());
        gameMapper.insert(game);

        GameRuntime runtime = new GameRuntime(game.getId(), room.getId(), room.getRoomCode(), seatPlayers);
        runtimes.put(game.getId(), runtime);

        // 定向发送夜间身份信息
        for (SeatPlayer sp : seatPlayers) {
            wsMessageService.sendToUser(sp.getUserId(),
                    new GameMessage(MessageType.NIGHT_INFO, game.getId(), room.getRoomCode(),
                            buildNightInfo(sp, seatPlayers)));
        }

        // 进入提名阶段
        runtime.setPhase(GamePhase.PROPOSE);
        broadcastPhase(runtime);
        wsMessageService.sendToRoom(room.getRoomCode(),
                new GameMessage(MessageType.ROOM_UPDATE, game.getId(), room.getRoomCode(), roomStatus(room)));

        return buildGameVO(runtime, null);
    }

    /** 查询对局详情（公共视角，viewer 可选用于填充本人身份） */
    public GameVO getGame(Long gameId, Long viewerId) {
        GameRuntime runtime = runtimes.get(gameId);
        if (runtime != null) {
            return buildGameVO(runtime, viewerId);
        }
        // 内存态缺失（如已结束/重启），退化为数据库快照
        Game game = gameMapper.selectById(gameId);
        if (game == null) {
            throw new BusinessException(404, "对局不存在");
        }
        return buildGameVOFromDb(game, viewerId);
    }

    /** 查询对局最终结果（含所有玩家角色） */
    public GameVO getResult(Long gameId) {
        GameRuntime runtime = runtimes.get(gameId);
        if (runtime != null) {
            if (runtime.getPhase() != GamePhase.FINISHED) {
                throw new BusinessException("对局尚未结束，无法查看身份");
            }
            return buildResultVO(runtime);
        }
        Game game = gameMapper.selectById(gameId);
        if (game == null) {
            throw new BusinessException(404, "对局不存在");
        }
        if (game.getWinner() == null) {
            throw new BusinessException("对局尚未结束，无法查看身份");
        }
        return buildResultVOFromDb(game);
    }

    /** 查询某用户的对局历史 */
    public List<GameHistory> getHistory(Long userId) {
        return gameHistoryMapper.selectList(new LambdaQueryWrapper<GameHistory>()
                .eq(GameHistory::getUserId, userId)
                .orderByDesc(GameHistory::getCreatedAt));
    }

    /** 查询本人夜间身份信息（供前端刷新/断线重连时主动拉取，定向返回） */
    public Map<String, Object> getNightInfo(Long gameId, Long userId) {
        if (userId == null) {
            throw new BusinessException("用户不能为空");
        }
        GameRuntime runtime = runtimes.get(gameId);
        if (runtime == null) {
            throw new BusinessException(404, "对局不存在或已结束");
        }
        SeatPlayer self = runtime.getPlayers().stream()
                .filter(sp -> sp.getUserId().equals(userId))
                .findFirst()
                .orElseThrow(() -> new BusinessException("你不是该对局的玩家"));
        return buildNightInfo(self, runtime.getPlayers());
    }

    // ==================== WebSocket：游戏操作 ====================

    /** 队长提名队员 */
    public void propose(Long gameId, ProposeRequest request) {
        GameRuntime rt = getRuntime(gameId);
        synchronized (rt) {
            requirePhase(rt, GamePhase.PROPOSE);
            if (request.getSeat() == null || request.getSeat() != rt.getLeaderSeat()) {
                throw new BusinessException("只有当前队长可以提名");
            }
            List<Integer> seats = request.getPlayerSeats();
            if (seats == null) {
                throw new BusinessException("提名名单不能为空");
            }
            int required = GameRule.teamSize(rt.getPlayers().size(), rt.getRound());
            if (seats.size() != required) {
                throw new BusinessException("本轮需提名 " + required + " 名队员");
            }
            Set<Integer> unique = new HashSet<>(seats);
            if (unique.size() != seats.size()) {
                throw new BusinessException("名单中存在重复座位");
            }
            for (Integer seat : seats) {
                validateSeat(rt, seat);
            }

            rt.setCurrentTeam(new ArrayList<>(seats));
            rt.setPhase(GamePhase.TEAM_VOTE);
            rt.getTeamVotes().clear();
            broadcastPhase(rt);
            broadcast(rt, MessageType.PROPOSE_TEAM, Map.of("team", seats, "leaderSeat", rt.getLeaderSeat()));
        }
    }

    /** 全员对名单投票 */
    public void voteTeam(Long gameId, VoteRequest request) {
        GameRuntime rt = getRuntime(gameId);
        synchronized (rt) {
            requirePhase(rt, GamePhase.TEAM_VOTE);
            Integer seat = request.getSeat();
            validateSeat(rt, seat);
            if (rt.getTeamVotes().containsKey(seat)) {
                throw new BusinessException("你已投过票");
            }
            Boolean approve = request.getApprove();
            if (approve == null) {
                throw new BusinessException("投票内容不能为空");
            }
            rt.getTeamVotes().put(seat, approve);

            if (rt.getTeamVotes().size() == rt.getPlayers().size()) {
                long approveCount = rt.getTeamVotes().values().stream().filter(Boolean::booleanValue).count();
                long rejectCount = rt.getPlayers().size() - approveCount;
                // 赞成票严格超过反对票（即超过半数）即通过
                boolean passed = approveCount > rejectCount;
                Map<String, Object> resultData = new LinkedHashMap<>();
                resultData.put("passed", passed);
                resultData.put("approveCount", approveCount);
                resultData.put("rejectCount", rejectCount);
                resultData.put("votes", rt.getTeamVotes());

                if (passed) {
                    rt.setPhase(GamePhase.QUEST);
                    rt.getQuestVotes().clear();
                    broadcast(rt, MessageType.TEAM_VOTE_RESULT, resultData);
                    broadcastPhase(rt);
                } else {
                    int failed = rt.getProposalFailedCount() + 1;
                    rt.setProposalFailedCount(failed);
                    if (failed >= GameRule.MAX_FAILED_PROPOSALS) {
                        broadcast(rt, MessageType.TEAM_VOTE_RESULT, resultData);
                        finish(rt, Faction.EVIL.name(), "连续 5 次提案被否决", false);
                    } else {
                        rt.setLeaderSeat((rt.getLeaderSeat() + 1) % rt.getPlayers().size());
                        rt.setCurrentTeam(new ArrayList<>());
                        rt.setPhase(GamePhase.PROPOSE);
                        broadcast(rt, MessageType.TEAM_VOTE_RESULT, resultData);
                        broadcastPhase(rt);
                    }
                }
            }
        }
    }

    /** 队员执行任务（忠臣强制成功） */
    public void questVote(Long gameId, QuestVoteRequest request) {
        GameRuntime rt = getRuntime(gameId);
        synchronized (rt) {
            requirePhase(rt, GamePhase.QUEST);
            Integer seat = request.getSeat();
            if (!rt.getCurrentTeam().contains(seat)) {
                throw new BusinessException("你不在本次任务队伍中");
            }
            if (rt.getQuestVotes().containsKey(seat)) {
                throw new BusinessException("你已投过票");
            }
            SeatPlayer sp = getSeatPlayer(rt, seat);
            boolean success = request.getSuccess() == null || request.getSuccess();
            // 忠臣只能投成功，后端强制纠正
            if (Faction.of(sp.getRole()) == Faction.GOOD) {
                success = true;
            }
            rt.getQuestVotes().put(seat, success);

            if (rt.getQuestVotes().size() == rt.getCurrentTeam().size()) {
                long failCount = rt.getQuestVotes().values().stream().filter(v -> !v).count();
                long successCount = rt.getCurrentTeam().size() - failCount;
                int required = GameRule.failsRequired(rt.getPlayers().size(), rt.getRound());
                boolean questSuccess = failCount < required;
                rt.getQuestResults().set(rt.getRound(), questSuccess);

                // 记录本轮历史（谁上车、成功/失败票数）
                rt.getQuestHistory().add(new QuestRecord(
                        rt.getRound() + 1,
                        new ArrayList<>(rt.getCurrentTeam()),
                        (int) successCount,
                        (int) failCount,
                        questSuccess));

                if (questSuccess) {
                    rt.setGoodWins(rt.getGoodWins() + 1);
                } else {
                    rt.setEvilWins(rt.getEvilWins() + 1);
                }

                Map<String, Object> resultData = new LinkedHashMap<>();
                resultData.put("round", rt.getRound() + 1);
                resultData.put("success", questSuccess);
                resultData.put("failCount", failCount);
                resultData.put("goodWins", rt.getGoodWins());
                resultData.put("evilWins", rt.getEvilWins());
                broadcast(rt, MessageType.QUEST_RESULT, resultData);

                if (rt.getEvilWins() >= GameRule.WINS_TO_END) {
                    finish(rt, Faction.EVIL.name(), "爪牙率先完成 3 次失败任务", false);
                } else if (rt.getGoodWins() >= GameRule.WINS_TO_END) {
                    rt.setPhase(GamePhase.ASSASSIN);
                    broadcast(rt, MessageType.ASSASSIN_PHASE, Map.of("leaderSeat", rt.getLeaderSeat()));
                    broadcastPhase(rt);
                } else {
                    rt.setRound(rt.getRound() + 1);
                    rt.setLeaderSeat((rt.getLeaderSeat() + 1) % rt.getPlayers().size());
                    rt.setCurrentTeam(new ArrayList<>());
                    rt.setProposalFailedCount(0);
                    rt.setPhase(GamePhase.PROPOSE);
                    broadcastPhase(rt);
                }
            }
        }
    }

    /** 刺客刺杀 */
    public void assassinate(Long gameId, AssassinateRequest request) {
        GameRuntime rt = getRuntime(gameId);
        synchronized (rt) {
            requirePhase(rt, GamePhase.ASSASSIN);
            SeatPlayer assassin = getSeatPlayer(rt, request.getSeat());
            if (assassin.getRole() != Role.ASSASSIN) {
                throw new BusinessException("只有刺客可以执行刺杀");
            }
            SeatPlayer target = getSeatPlayer(rt, request.getTargetSeat());
            boolean killedMerlin = target.getRole() == Role.MERLIN;
            finish(rt, killedMerlin ? Faction.EVIL.name() : Faction.GOOD.name(),
                    killedMerlin ? "刺客成功刺杀梅林" : "刺客刺杀失败", killedMerlin);
        }
    }

    // ==================== 内部工具 ====================

    private GameRuntime getRuntime(Long gameId) {
        GameRuntime runtime = runtimes.get(gameId);
        if (runtime == null) {
            throw new BusinessException(404, "对局不存在或已结束");
        }
        return runtime;
    }

    private void requirePhase(GameRuntime rt, GamePhase expected) {
        if (rt.getPhase() != expected) {
            throw new BusinessException("当前阶段不允许该操作");
        }
    }

    private void validateSeat(GameRuntime rt, Integer seat) {
        if (seat == null || seat < 0 || seat >= rt.getPlayers().size()) {
            throw new BusinessException("无效的座位号");
        }
    }

    private SeatPlayer getSeatPlayer(GameRuntime rt, Integer seat) {
        validateSeat(rt, seat);
        return rt.getPlayers().get(seat);
    }

    private void finish(GameRuntime rt, String winner, String reason, boolean assassinatedMerlin) {
        rt.setWinner(winner);
        rt.setPhase(GamePhase.FINISHED);

        Game game = gameMapper.selectById(rt.getGameId());
        if (game != null) {
            game.setPhase(GamePhase.FINISHED.name());
            game.setWinner(winner);
            game.setGoodWins(rt.getGoodWins());
            game.setEvilWins(rt.getEvilWins());
            game.setRoundNo(rt.getRound() + 1);
            game.setEndedAt(LocalDateTime.now());
            gameMapper.updateById(game);
        }

        Room room = roomMapper.selectById(rt.getRoomId());
        if (room != null) {
            room.setStatus(Room.STATUS_FINISHED);
            room.setUpdatedAt(LocalDateTime.now());
            roomMapper.updateById(room);
        }

        LocalDateTime now = LocalDateTime.now();
        for (SeatPlayer sp : rt.getPlayers()) {
            Faction faction = Faction.of(sp.getRole());
            boolean win = faction.name().equalsIgnoreCase(winner);
            GameHistory history = new GameHistory();
            history.setGameId(rt.getGameId());
            history.setUserId(sp.getUserId());
            history.setRole(sp.getRole().name());
            history.setFaction(faction.name());
            history.setResult(win ? "win" : "lose");
            history.setAssassinKilledMerlin(assassinatedMerlin && sp.getRole() == Role.ASSASSIN ? 1 : 0);
            history.setCreatedAt(now);
            gameHistoryMapper.insert(history);
        }

        Map<String, Object> overData = new LinkedHashMap<>();
        overData.put("winner", winner);
        overData.put("reason", reason);
        overData.put("players", playerRoles(rt));
        broadcast(rt, MessageType.GAME_OVER, overData);
        if (room != null) {
            wsMessageService.sendToRoom(room.getRoomCode(),
                    new GameMessage(MessageType.ROOM_UPDATE, rt.getGameId(), room.getRoomCode(), roomStatus(room)));
        }
    }

    private List<Map<String, Object>> playerRoles(GameRuntime rt) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (SeatPlayer sp : rt.getPlayers()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("seat", sp.getSeat());
            m.put("userId", sp.getUserId());
            m.put("nickname", sp.getNickname());
            m.put("role", sp.getRole().name());
            m.put("roleName", sp.getRole().getDisplayName());
            m.put("faction", Faction.of(sp.getRole()).name());
            list.add(m);
        }
        return list;
    }

    private Map<String, Object> roomStatus(Room room) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("roomId", room.getId());
        m.put("roomCode", room.getRoomCode());
        m.put("status", room.getStatus());
        return m;
    }

    /** 构造某玩家的夜间可见信息 */
    private Map<String, Object> buildNightInfo(SeatPlayer self, List<SeatPlayer> allPlayers) {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("role", self.getRole().name());
        info.put("roleName", self.getRole().getDisplayName());
        info.put("faction", Faction.of(self.getRole()).name());
        // 上车前即可识别身份（开局即翻牌）
        info.put("visibleSeats", visibleSeats(self, allPlayers));
        info.put("visiblePlayers", visiblePlayers(self, allPlayers));
        return info;
    }

    /** 返回"我"能看到身份的其他玩家完整信息（含角色），供前端卡牌展示 */
    private List<Map<String, Object>> visiblePlayers(SeatPlayer self, List<SeatPlayer> allPlayers) {
        List<Integer> seats = visibleSeats(self, allPlayers);
        List<Map<String, Object>> result = new ArrayList<>();
        for (SeatPlayer sp : allPlayers) {
            if (seats.contains(sp.getSeat())) {
                // 派西维尔分不清梅林与莫甘娜：两者都显示为"梅林？"（且莫甘娜伪装为梅林）
                Role displayRole = sp.getRole();
                String displayName = sp.getRole().getDisplayName();
                if (self.getRole() == Role.PERCIVAL
                        && (sp.getRole() == Role.MERLIN || sp.getRole() == Role.MORGANA)) {
                    displayRole = Role.MERLIN;
                    displayName = "梅林？";
                } else if (self.getRole() == Role.MORGANA
                        || self.getRole() == Role.ASSASSIN
                        || self.getRole() == Role.MORDRED
                        || self.getRole() == Role.MERLIN) {
                    // 爪牙互相认识，以及梅林识别爪牙：都只显示"爪牙"牌，不暴露具体角色
                    displayName = "爪牙";
                }
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("seat", sp.getSeat());
                m.put("userId", sp.getUserId());
                m.put("nickname", sp.getNickname());
                m.put("role", displayRole.name());
                m.put("roleName", displayName);
                m.put("faction", Faction.of(displayRole).name());
                result.add(m);
            }
        }
        return result;
    }

    private List<Integer> visibleSeats(SeatPlayer self, List<SeatPlayer> allPlayers) {
        return switch (self.getRole()) {
            case MERLIN -> evilSeatsExcluding(Role.MORDRED, allPlayers);
            case PERCIVAL -> seatsOf(allPlayers, Role.MERLIN, Role.MORGANA);
            case MORGANA, ASSASSIN, MORDRED -> evilSeatsExcluding(Role.OBERON, allPlayers).stream()
                    .filter(seat -> seat != self.getSeat()).toList();
            case OBERON, SERVANT -> List.of();
        };
    }

    private List<Integer> evilSeatsExcluding(Role excluded, List<SeatPlayer> allPlayers) {
        List<Integer> result = new ArrayList<>();
        for (SeatPlayer sp : allPlayers) {
            if (Faction.of(sp.getRole()) == Faction.EVIL && sp.getRole() != excluded) {
                result.add(sp.getSeat());
            }
        }
        return result;
    }

    private List<Integer> seatsOf(List<SeatPlayer> allPlayers, Role... roles) {
        Set<Role> roleSet = Set.of(roles);
        List<Integer> result = new ArrayList<>();
        for (SeatPlayer sp : allPlayers) {
            if (roleSet.contains(sp.getRole())) {
                result.add(sp.getSeat());
            }
        }
        return result;
    }

    private GameVO buildGameVO(GameRuntime rt, Long viewerId) {
        GameVO vo = new GameVO();
        vo.setGameId(rt.getGameId());
        vo.setRoomId(rt.getRoomId());
        vo.setPhase(rt.getPhase().name());
        vo.setRoundNo(rt.getRound() + 1);
        vo.setGoodWins(rt.getGoodWins());
        vo.setEvilWins(rt.getEvilWins());
        vo.setLeaderSeat(rt.getLeaderSeat());
        vo.setCurrentTeam(new ArrayList<>(rt.getCurrentTeam()));
        vo.setWinner(rt.getWinner());
        vo.setPlayers(buildPlayersVO(rt, viewerId));
        vo.setQuestResults(new ArrayList<>(rt.getQuestResults()));
        vo.setQuestHistory(buildQuestHistoryVO(rt));
        return vo;
    }

    private List<QuestRecordVO> buildQuestHistoryVO(GameRuntime rt) {
        List<QuestRecordVO> list = new ArrayList<>();
        for (QuestRecord r : rt.getQuestHistory()) {
            QuestRecordVO vo = new QuestRecordVO();
            vo.setRound(r.getRound());
            vo.setSeats(new ArrayList<>(r.getSeats()));
            vo.setSuccessCount(r.getSuccessCount());
            vo.setFailCount(r.getFailCount());
            vo.setSuccess(r.isSuccess());
            list.add(vo);
        }
        return list;
    }

    private GameVO buildResultVO(GameRuntime rt) {
        GameVO vo = buildGameVO(rt, null);
        vo.setPlayers(roleRevealedPlayers(rt));
        return vo;
    }

    private List<PlayerVO> buildPlayersVO(GameRuntime rt, Long viewerId) {
        List<PlayerVO> players = new ArrayList<>();
        for (SeatPlayer sp : rt.getPlayers()) {
            PlayerVO p = new PlayerVO();
            p.setUserId(sp.getUserId());
            p.setNickname(sp.getNickname());
            p.setSeat(sp.getSeat());
            if (viewerId != null && viewerId.equals(sp.getUserId())) {
                p.setRole(sp.getRole().name());
                p.setFaction(Faction.of(sp.getRole()).name());
            }
            players.add(p);
        }
        return players;
    }

    private List<PlayerVO> roleRevealedPlayers(GameRuntime rt) {
        List<PlayerVO> players = new ArrayList<>();
        for (SeatPlayer sp : rt.getPlayers()) {
            PlayerVO p = new PlayerVO();
            p.setUserId(sp.getUserId());
            p.setNickname(sp.getNickname());
            p.setSeat(sp.getSeat());
            p.setRole(sp.getRole().name());
            p.setFaction(Faction.of(sp.getRole()).name());
            players.add(p);
        }
        return players;
    }

    private GameVO buildGameVOFromDb(Game game, Long viewerId) {
        GameVO vo = new GameVO();
        vo.setGameId(game.getId());
        vo.setRoomId(game.getRoomId());
        vo.setPhase(game.getPhase());
        vo.setRoundNo(game.getRoundNo());
        vo.setGoodWins(game.getGoodWins());
        vo.setEvilWins(game.getEvilWins());
        vo.setLeaderSeat(game.getLeaderSeat());
        vo.setWinner(game.getWinner());
        vo.setCurrentTeam(new ArrayList<>());
        vo.setQuestResults(new ArrayList<>(Collections.nCopies(GameRule.ROUNDS, null)));
        vo.setPlayers(dbPlayers(game.getRoomId(), viewerId, game.getWinner() != null));
        return vo;
    }

    private GameVO buildResultVOFromDb(Game game) {
        GameVO vo = buildGameVOFromDb(game, null);
        vo.setPlayers(dbPlayers(game.getRoomId(), null, true));
        return vo;
    }

    private List<PlayerVO> dbPlayers(Long roomId, Long viewerId, boolean revealRoles) {
        List<PlayerVO> players = new ArrayList<>();
        List<RoomPlayer> rps = roomPlayerMapper.selectList(new LambdaQueryWrapper<RoomPlayer>()
                .eq(RoomPlayer::getRoomId, roomId).orderByAsc(RoomPlayer::getSeat));
        for (RoomPlayer rp : rps) {
            String name = sysAuthService.username(rp.getUserId());
            PlayerVO p = new PlayerVO();
            p.setUserId(rp.getUserId());
            p.setNickname(name != null ? name : "未知");
            p.setSeat(rp.getSeat());
            if (revealRoles || (viewerId != null && viewerId.equals(rp.getUserId()))) {
                p.setRole(rp.getRole());
                p.setFaction(rp.getFaction());
            }
            players.add(p);
        }
        return players;
    }

    private void broadcastPhase(GameRuntime rt) {
        broadcast(rt, MessageType.PHASE_CHANGE, buildGameVO(rt, null));
    }

    private void broadcast(GameRuntime rt, String type, Object data) {
        wsMessageService.sendToGame(rt.getGameId(),
                new GameMessage(type, rt.getGameId(), rt.getRoomCode(), data));
    }
}
