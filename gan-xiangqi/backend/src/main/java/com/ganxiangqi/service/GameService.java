package com.ganxiangqi.service;

import com.ganxiangqi.ai.AiLevel;
import com.ganxiangqi.ai.AiTurnEvent;
import com.ganxiangqi.common.BusinessException;
import com.ganxiangqi.dto.GameVO;
import com.ganxiangqi.dto.LegalMoveVO;
import com.ganxiangqi.dto.MoveRequest;
import com.ganxiangqi.dto.MoveVO;
import com.ganxiangqi.dto.UndoRequestVO;
import com.ganxiangqi.dto.XqPlayerVO;
import com.ganxiangqi.engine.Side;
import com.ganxiangqi.engine.XiangqiEngine;
import com.ganxiangqi.engine.XiangqiMove;
import com.ganxiangqi.engine.XiangqiNotation;
import com.ganxiangqi.model.GameRecord;
import com.ganxiangqi.model.MoveRecord;
import com.ganxiangqi.model.RoomRecord;
import com.ganxiangqi.mapper.XqDataMapper;
import com.ganxiangqi.ws.GameMessage;
import com.ganxiangqi.ws.MessageType;
import com.ganxiangqi.ws.WsPublisher;
import com.gansys.auth.SysAuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 中国象棋对局：开局、落子校验、将军/将死/困毙/认输判定与棋谱落库。
 *
 * <p>所有规则判定在后端完成；前端拿到的 legalMoves 仅用于选中高亮。
 * 每一步落子都会写入数据库，并广播完整局面给对局双方。</p>
 */
@Service
@RequiredArgsConstructor(onConstructor_ = {@Autowired})
public class GameService {

    private final XqDataMapper mapper;
    private final RoomService roomService;
    private final XqLocks locks;
    private final SysAuthService sysAuthService;
    private final WsPublisher wsPublisher;
    private final ApplicationEventPublisher eventPublisher;

    public GameService(XqDataMapper mapper, RoomService roomService, XqLocks locks,
                       SysAuthService sysAuthService, WsPublisher wsPublisher) {
        this(mapper, roomService, locks, sysAuthService, wsPublisher, event -> { });
    }

    /** 房主开局：固定红方先行 */
    public GameVO start(Long roomId, Long userId) {
        if (roomId == null) {
            throw new BusinessException("房间不能为空");
        }
        RoomRecord found = roomService.requireRoom(roomId);
        synchronized (locks.forRoom(found.id())) {
            RoomRecord room = roomService.requireRoom(roomId);
            if (userId == null || !userId.equals(room.hostId())) {
                throw new BusinessException("只有房主可以开始对局");
            }
            if (room.status() != RoomRecord.STATUS_WAITING) {
                throw new BusinessException("对局已开始或已结束");
            }
            if (room.redUserId() == null || room.blackUserId() == null) {
                throw new BusinessException("还需要一位对手加入才能开始");
            }

            LocalDateTime now = LocalDateTime.now();
            GameRecord draft = new GameRecord(null, room.id(), room.redUserId(), room.blackUserId(),
                    XiangqiEngine.INITIAL_FEN, Side.RED.name(), GameRecord.STATUS_PLAYING,
                    null, null, 0, 0, null, null, null, null, now, now, null, null);
            long gameId = mapper.insertGame(draft);
            GameRecord game = new GameRecord(gameId, room.id(), room.redUserId(), room.blackUserId(),
                    XiangqiEngine.INITIAL_FEN, Side.RED.name(), GameRecord.STATUS_PLAYING,
                    null, null, 0, 0, null, null, null, null, now, now, null, null);

            RoomRecord updatedRoom = new RoomRecord(room.id(), room.roomCode(), room.hostId(),
                    room.redUserId(), room.blackUserId(), RoomRecord.STATUS_PLAYING, gameId,
                    room.createdAt(), now);
            mapper.updateRoom(updatedRoom);

            GameVO vo = buildGameVO(game, updatedRoom.roomCode());
            publishGame(game, vo);
            roomService.broadcastRoom(updatedRoom);
            scheduleAiTurn(game, 0);
            return vo;
        }
    }

    /** 查询对局详情（任何已登录用户可只读查看；走子权限在 move 中校验） */
    public GameVO getGame(Long gameId) {
        GameRecord found = requireGame(gameId);
        synchronized (locks.forRoom(found.roomId())) {
            GameRecord game = requireGame(gameId);
            RoomRecord room = roomService.requireRoom(game.roomId());
            return buildGameVO(game, room.roomCode());
        }
    }

    /** 落子（后端权威校验走法、行棋方、是否送将） */
    public GameVO move(Long gameId, Long userId, MoveRequest req) {
        return moveInternal(gameId, userId, req, null, null);
    }

    /**
     * 仅供 AI 调度器调用：在房间锁内校验“仍是等待这次思考的最新局面”后，以同一套规则落子。
     * 若玩家已经悔棋/重开导致局面版本变化，返回 null 而不是抛错或落下过期着法。
     */
    public GameVO aiMove(Long gameId, Long aiUserId, MoveRequest req, int expectedMoveCount,
                         String expectedBoardFen) {
        return moveInternal(gameId, aiUserId, req, expectedMoveCount, expectedBoardFen);
    }

    private GameVO moveInternal(Long gameId, Long userId, MoveRequest req, Integer expectedAiMoveCount,
                                String expectedBoardFen) {
        GameRecord found = requireGame(gameId);
        synchronized (locks.forRoom(found.roomId())) {
            GameRecord game = requireGame(gameId);
            boolean aiInvocation = expectedAiMoveCount != null;
            if (aiInvocation) {
                boolean stale = !isAiControlled(game)
                        || !Objects.equals(userId, game.blackUserId())
                        || expectedAiMoveCount != game.moveCount()
                        // 仅比较手数会被“悔棋后改走另一着”绕过：手数会回到同一个值，必须同时核对局面。
                        || !Objects.equals(expectedBoardFen, game.boardFen())
                        || !Side.BLACK.name().equals(game.sideToMove())
                        || game.undoRequestUserId() != null;
                if (stale) {
                    return null;
                }
            } else if (AiLevel.isAiId(userId)) {
                throw new BusinessException(403, "AI 棋手由系统托管，不能直接替它走棋");
            }
            if (!GameRecord.STATUS_PLAYING.equals(game.status())) {
                throw new BusinessException("对局已结束");
            }
            Side mover = sideOfUser(game, userId);
            if (mover == null) {
                throw new BusinessException(403, "你不是本局棋手");
            }
            if (game.undoRequestUserId() != null) {
                throw new BusinessException("当前有待回应的悔棋申请，请先处理后再走棋");
            }
            if (!mover.name().equals(game.sideToMove())) {
                throw new BusinessException("还没轮到你走棋");
            }
            if (req == null || req.fromRow() == null || req.fromCol() == null
                    || req.toRow() == null || req.toCol() == null) {
                throw new BusinessException("走法参数不完整");
            }
            int fr = req.fromRow();
            int fc = req.fromCol();
            int tr = req.toRow();
            int tc = req.toCol();
            if (fr < 0 || fr >= XiangqiEngine.ROWS || fc < 0 || fc >= XiangqiEngine.COLS
                    || tr < 0 || tr >= XiangqiEngine.ROWS || tc < 0 || tc >= XiangqiEngine.COLS) {
                throw new BusinessException("目标位置超出棋盘");
            }

            char[][] board = XiangqiEngine.parseFen(game.boardFen());
            XiangqiMove chosen = null;
            for (XiangqiMove candidate : XiangqiEngine.legalMoves(board, mover)) {
                if (candidate.fromRow() == fr && candidate.fromCol() == fc
                        && candidate.toRow() == tr && candidate.toCol() == tc) {
                    chosen = candidate;
                    break;
                }
            }
            if (chosen == null) {
                throw new BusinessException("这一步不符合走棋规则（不能送将或将帅照面）");
            }

            LocalDateTime now = LocalDateTime.now();
            String notation = XiangqiNotation.describe(board, chosen);
            char[][] nextBoard = XiangqiEngine.applyMove(board, chosen);
            Side opponent = mover.opposite();
            boolean captured = chosen.captured() != 0;
            int newNoCapture = captured ? 0 : game.noCapturePlies() + 1;
            int newMoveCount = game.moveCount() + 1;

            boolean opponentInCheck = XiangqiEngine.isInCheck(nextBoard, opponent);
            boolean opponentHasMove = !XiangqiEngine.legalMoves(nextBoard, opponent).isEmpty();

            String newStatus = GameRecord.STATUS_PLAYING;
            String reason = null;
            Long winnerUserId = null;
            LocalDateTime endedAt = null;
            if (!opponentHasMove) {
                newStatus = mover == Side.RED ? GameRecord.STATUS_RED_WIN : GameRecord.STATUS_BLACK_WIN;
                reason = opponentInCheck ? "将死" : "困毙";
                winnerUserId = mover == Side.RED ? game.redUserId() : game.blackUserId();
                endedAt = now;
            } else if (newNoCapture >= XiangqiEngine.DRAW_NO_CAPTURE_PLIES) {
                newStatus = GameRecord.STATUS_DRAW;
                reason = "六十回合无吃子";
                endedAt = now;
            }

            GameRecord updated = new GameRecord(game.id(), game.roomId(), game.redUserId(), game.blackUserId(),
                    XiangqiEngine.toFen(nextBoard), opponent.name(), newStatus, reason, winnerUserId,
                    newMoveCount, newNoCapture, fr, fc, tr, tc, game.createdAt(), now, endedAt, null);
            mapper.updateGame(updated);

            mapper.insertMove(new MoveRecord(null, game.id(), newMoveCount, userId, mover.name(),
                    String.valueOf(chosen.piece()), captured ? String.valueOf(chosen.captured()) : null,
                    fr, fc, tr, tc, notation, updated.boardFen(), now));

            RoomRecord room = roomService.requireRoom(updated.roomId());
            boolean finished = !GameRecord.STATUS_PLAYING.equals(newStatus);
            if (finished) {
                room = finishRoom(room, now);
            }
            GameVO vo = buildGameVO(updated, room.roomCode());
            publishGame(updated, vo);
            if (finished) {
                roomService.broadcastRoom(room);
            }
            if (!finished) {
                scheduleAiTurn(updated, newMoveCount);
            }
            return vo;
        }
    }

    /** 认输：对方获胜 */
    public GameVO resign(Long gameId, Long userId) {
        GameRecord found = requireGame(gameId);
        synchronized (locks.forRoom(found.roomId())) {
            GameRecord game = requireGame(gameId);
            if (!GameRecord.STATUS_PLAYING.equals(game.status())) {
                throw new BusinessException("对局已结束");
            }
            Side resignSide = sideOfUser(game, userId);
            if (resignSide == null) {
                throw new BusinessException(403, "你不是本局棋手");
            }
            Side winnerSide = resignSide.opposite();
            LocalDateTime now = LocalDateTime.now();
            String status = winnerSide == Side.RED ? GameRecord.STATUS_RED_WIN : GameRecord.STATUS_BLACK_WIN;
            Long winnerUserId = winnerSide == Side.RED ? game.redUserId() : game.blackUserId();
            GameRecord updated = new GameRecord(game.id(), game.roomId(), game.redUserId(), game.blackUserId(),
                    game.boardFen(), game.sideToMove(), status, "认输", winnerUserId,
                    game.moveCount(), game.noCapturePlies(), game.lastFromRow(), game.lastFromCol(),
                    game.lastToRow(), game.lastToCol(), game.createdAt(), now, now, null);
            mapper.updateGame(updated);

            RoomRecord room = finishRoom(roomService.requireRoom(updated.roomId()), now);
            GameVO vo = buildGameVO(updated, room.roomCode());
            publishGame(updated, vo);
            roomService.broadcastRoom(room);
            return vo;
        }
    }

    /**
     * 申请悔棋：撤回申请人最近一次走棋，需对手同意后才生效。
     * 若对手已经应招，则一并撤回对手随后的一步，让棋盘回到申请人上次走棋之前。
     */
    @Transactional
    public GameVO requestUndo(Long gameId, Long userId) {
        GameRecord found = requireGame(gameId);
        synchronized (locks.forRoom(found.roomId())) {
            GameRecord game = requireGame(gameId);
            requirePlayingForUndo(game);
            if (sideOfUser(game, userId) == null) {
                throw new BusinessException(403, "你不是本局棋手");
            }
            if (game.undoRequestUserId() != null) {
                if (game.undoRequestUserId().equals(userId)) {
                    throw new BusinessException("悔棋申请已发送，请等待对方回应");
                }
                throw new BusinessException("对方已申请悔棋，请先同意或拒绝");
            }
            List<MoveRecord> moves = mapper.listMoves(game.id());
            int lastOwnIndex = lastOwnMoveIndex(moves, userId);
            if (lastOwnIndex < 0) {
                throw new BusinessException("你还没有走过棋，无法悔棋");
            }
            int undoPlies = moves.size() - lastOwnIndex;
            if (undoPlies < 1 || undoPlies > 2) {
                throw new BusinessException("当前局面无法悔棋，请重新发起");
            }
            LocalDateTime now = LocalDateTime.now();
            if (isAiControlled(game)) {
                // 人机对局：对手是系统托管的 AI，视为立即同意悔棋，不产生待回应的申请。
                GameRecord rewound = applyAcceptedUndo(game, moves, lastOwnIndex, now);
                RoomRecord room = roomService.requireRoom(rewound.roomId());
                GameVO vo = buildGameVO(rewound, room.roomCode());
                publishGame(rewound, vo);
                scheduleAiTurn(rewound, rewound.moveCount());
                return vo;
            }
            GameRecord updated = withUndoRequest(game, userId, now);
            mapper.updateGame(updated);
            RoomRecord room = roomService.requireRoom(updated.roomId());
            GameVO vo = buildGameVO(updated, room.roomCode());
            publishGame(updated, vo);
            return vo;
        }
    }

    /**
     * 回应悔棋申请。仅对手可以同意或拒绝；同意后在同一房间锁内回退棋盘并删除被撤回的棋谱。
     */
    @Transactional
    public GameVO respondUndo(Long gameId, Long userId, Boolean accept) {
        if (accept == null) {
            throw new BusinessException("请选择同意或拒绝悔棋");
        }
        GameRecord found = requireGame(gameId);
        synchronized (locks.forRoom(found.roomId())) {
            GameRecord game = requireGame(gameId);
            requirePlayingForUndo(game);
            if (sideOfUser(game, userId) == null) {
                throw new BusinessException(403, "你不是本局棋手");
            }
            Long requesterId = game.undoRequestUserId();
            if (requesterId == null) {
                throw new BusinessException("没有待处理的悔棋申请");
            }
            if (requesterId.equals(userId)) {
                throw new BusinessException("请等待对方回应悔棋申请");
            }
            LocalDateTime now = LocalDateTime.now();
            GameRecord updated;
            int keepMoveCount = -1;
            if (!accept) {
                updated = withUndoRequest(game, null, now);
                mapper.updateGame(updated);
            } else {
                List<MoveRecord> moves = mapper.listMoves(game.id());
                int lastOwnIndex = lastOwnMoveIndex(moves, requesterId);
                Side requesterSide = sideOfUser(game, requesterId);
                if (lastOwnIndex < 0 || requesterSide == null) {
                    throw new BusinessException("悔棋申请已失效，请重新发起");
                }
                int undoPlies = moves.size() - lastOwnIndex;
                if (undoPlies < 1 || undoPlies > 2) {
                    throw new BusinessException("悔棋申请已失效，请重新发起");
                }
                updated = applyAcceptedUndo(game, moves, lastOwnIndex, now);
                keepMoveCount = updated.moveCount();
            }
            RoomRecord room = roomService.requireRoom(updated.roomId());
            GameVO vo = buildGameVO(updated, room.roomCode());
            publishGame(updated, vo);
            // 对局若回到 AI 的回合（AI 自己申请悔棋后获得同意/拒绝），重新安排它思考当前局面。
            scheduleAiTurn(updated, updated.moveCount());
            return vo;
        }
    }

    /** 申请人撤销尚未回应的悔棋申请。 */
    public GameVO cancelUndo(Long gameId, Long userId) {
        GameRecord found = requireGame(gameId);
        synchronized (locks.forRoom(found.roomId())) {
            GameRecord game = requireGame(gameId);
            requirePlayingForUndo(game);
            if (sideOfUser(game, userId) == null) {
                throw new BusinessException(403, "你不是本局棋手");
            }
            Long requesterId = game.undoRequestUserId();
            if (requesterId == null) {
                throw new BusinessException("没有待处理的悔棋申请");
            }
            if (!requesterId.equals(userId)) {
                throw new BusinessException(403, "只有申请人可以撤销悔棋申请");
            }
            LocalDateTime now = LocalDateTime.now();
            GameRecord updated = withUndoRequest(game, null, now);
            mapper.updateGame(updated);
            RoomRecord room = roomService.requireRoom(updated.roomId());
            GameVO vo = buildGameVO(updated, room.roomCode());
            publishGame(updated, vo);
            scheduleAiTurn(updated, updated.moveCount());
            return vo;
        }
    }

    /** 撤回到申请人最近一步之前：删除之后的棋谱，恢复保留棋谱最后一步的盘面并重新累计无吃子。 */
    private GameRecord applyAcceptedUndo(GameRecord game, List<MoveRecord> moves, int lastOwnIndex, LocalDateTime now) {
        Side requesterSide = sideOfUser(game, moves.get(lastOwnIndex).userId());
        if (requesterSide == null) {
            throw new BusinessException("悔棋申请已失效，请重新发起");
        }
        List<MoveRecord> kept = new ArrayList<>(moves.subList(0, lastOwnIndex));
        int keepMoveCount = kept.size();
        MoveRecord lastKept = kept.isEmpty() ? null : kept.get(kept.size() - 1);
        String boardFen = lastKept == null ? XiangqiEngine.INITIAL_FEN : lastKept.fenAfter();
        GameRecord updated = new GameRecord(game.id(), game.roomId(), game.redUserId(), game.blackUserId(),
                boardFen, requesterSide.name(), GameRecord.STATUS_PLAYING, null, null,
                keepMoveCount, countNoCapturePlies(kept),
                lastKept == null ? null : lastKept.fromRow(),
                lastKept == null ? null : lastKept.fromCol(),
                lastKept == null ? null : lastKept.toRow(),
                lastKept == null ? null : lastKept.toCol(),
                game.createdAt(), now, null, null);
        mapper.updateGame(updated);
        mapper.deleteMovesAfter(game.id(), keepMoveCount);
        return updated;
    }

    private RoomRecord finishRoom(RoomRecord room, LocalDateTime now) {
        RoomRecord finished = new RoomRecord(room.id(), room.roomCode(), room.hostId(), room.redUserId(),
                room.blackUserId(), RoomRecord.STATUS_FINISHED, room.gameId(), room.createdAt(), now);
        mapper.updateRoom(finished);
        return finished;
    }

    private GameRecord requireGame(Long gameId) {
        GameRecord game = mapper.findGameById(gameId);
        if (game == null) {
            throw new BusinessException(404, "对局不存在");
        }
        return game;
    }

    private Side sideOfUser(GameRecord game, Long userId) {
        if (userId == null) {
            return null;
        }
        if (userId.equals(game.redUserId())) {
            return Side.RED;
        }
        if (userId.equals(game.blackUserId())) {
            return Side.BLACK;
        }
        return null;
    }

    private void requirePlayingForUndo(GameRecord game) {
        if (!GameRecord.STATUS_PLAYING.equals(game.status())) {
            throw new BusinessException("对局已结束，无法悔棋");
        }
    }

    /** 返回该用户最近一步棋在 moves 中的下标（0 开始）；没走过棋返回 -1。 */
    private static int lastOwnMoveIndex(List<MoveRecord> moves, Long userId) {
        if (userId == null) {
            return -1;
        }
        for (int i = moves.size() - 1; i >= 0; i--) {
            if (Objects.equals(moves.get(i).userId(), userId)) {
                return i;
            }
        }
        return -1;
    }

    /** 按保留下来的棋谱从 0 重新累计连续未吃子的半回合数（没有吃子记录则每个半回合 +1）。 */
    private static int countNoCapturePlies(List<MoveRecord> moves) {
        int count = 0;
        for (MoveRecord move : moves) {
            count = move.captured() == null ? count + 1 : 0;
        }
        return count;
    }

    private static GameRecord withUndoRequest(GameRecord game, Long undoRequestUserId, LocalDateTime now) {
        return new GameRecord(game.id(), game.roomId(), game.redUserId(), game.blackUserId(),
                game.boardFen(), game.sideToMove(), game.status(), game.resultReason(), game.winnerUserId(),
                game.moveCount(), game.noCapturePlies(), game.lastFromRow(), game.lastFromCol(),
                game.lastToRow(), game.lastToCol(), game.createdAt(), now, game.endedAt(), undoRequestUserId);
    }

    private static boolean isAiControlled(GameRecord game) {
        return AiLevel.isAiId(game.blackUserId());
    }

    /**
     * 只有轮到黑方且对手是托管 AI 时才发布思考事件；事件不携带任何认证凭据。
     * 在事务中（悔棋同意/拒绝）等到提交后再发布，避免后台读到尚未提交的旧局面。
     */
    private void scheduleAiTurn(GameRecord game, int expectedMoveCount) {
        if (!GameRecord.STATUS_PLAYING.equals(game.status())
                || game.undoRequestUserId() != null
                || !Side.BLACK.name().equals(game.sideToMove())
                || !isAiControlled(game)) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    eventPublisher.publishEvent(new AiTurnEvent(game.id(), expectedMoveCount, game.blackUserId()));
                }
            });
        } else {
            eventPublisher.publishEvent(new AiTurnEvent(game.id(), expectedMoveCount, game.blackUserId()));
        }
    }

    private GameVO buildGameVO(GameRecord game, String roomCode) {
        XqPlayerVO red = new XqPlayerVO(game.redUserId(), playerName(game.redUserId()), Side.RED.name());
        XqPlayerVO black = new XqPlayerVO(game.blackUserId(), playerName(game.blackUserId()), Side.BLACK.name());

        char[][] board = XiangqiEngine.parseFen(game.boardFen());
        List<String> rows = new ArrayList<>(XiangqiEngine.ROWS);
        for (char[] row : board) {
            rows.add(new String(row).replace('\0', '0'));
        }

        List<MoveVO> moves = new ArrayList<>();
        List<MoveRecord> moveRecords = mapper.listMoves(game.id());
        for (MoveRecord record : moveRecords) {
            moves.add(new MoveVO(record.moveNo(), record.userId(), record.side(), record.piece(),
                    record.captured(), record.fromRow(), record.fromCol(), record.toRow(), record.toCol(),
                    record.notation()));
        }
        MoveVO lastMove = moves.isEmpty() ? null : moves.get(moves.size() - 1);

        boolean playing = GameRecord.STATUS_PLAYING.equals(game.status());
        Side sideToMove = Side.valueOf(game.sideToMove());
        boolean inCheck = playing && XiangqiEngine.isInCheck(board, sideToMove);
        List<LegalMoveVO> legalMoves = new ArrayList<>();
        if (playing) {
            for (XiangqiMove move : XiangqiEngine.legalMoves(board, sideToMove)) {
                legalMoves.add(new LegalMoveVO(move.fromRow(), move.fromCol(), move.toRow(), move.toCol(),
                        String.valueOf(move.piece()),
                        move.captured() == 0 ? null : String.valueOf(move.captured())));
            }
        }

        UndoRequestVO undoRequest = buildUndoRequest(game, moveRecords, red, black);
        return new GameVO(game.id(), game.roomId(), roomCode, game.status(), game.sideToMove(), rows,
                red, black, winnerSide(game), game.winnerUserId(), game.resultReason(), inCheck,
                game.moveCount(), game.noCapturePlies(), lastMove, moves, legalMoves, undoRequest);
    }

    private UndoRequestVO buildUndoRequest(GameRecord game, List<MoveRecord> moves,
                                           XqPlayerVO red, XqPlayerVO black) {
        Long requesterId = game.undoRequestUserId();
        if (requesterId == null || !GameRecord.STATUS_PLAYING.equals(game.status())) {
            return null;
        }
        int lastOwnIndex = lastOwnMoveIndex(moves, requesterId);
        if (lastOwnIndex < 0) {
            return null;
        }
        int undoPlies = moves.size() - lastOwnIndex;
        if (undoPlies < 1 || undoPlies > 2) {
            return null;
        }
        XqPlayerVO requester = requesterId.equals(red.userId()) ? red
                : requesterId.equals(black.userId()) ? black : null;
        if (requester == null) {
            return null;
        }
        return new UndoRequestVO(requesterId, requester.nickname(), requester.side(), undoPlies);
    }

    private String winnerSide(GameRecord game) {
        if (GameRecord.STATUS_RED_WIN.equals(game.status())) {
            return Side.RED.name();
        }
        if (GameRecord.STATUS_BLACK_WIN.equals(game.status())) {
            return Side.BLACK.name();
        }
        return null;
    }

    private String playerName(Long userId) {
        if (AiLevel.isAiId(userId)) {
            return AiLevel.displayNameForId(userId);
        }
        String name = sysAuthService.username(userId);
        return name != null ? name : "未知";
    }

    private void publishGame(GameRecord game, GameVO vo) {
        RoomRecord room = roomService.requireRoom(game.roomId());
        wsPublisher.toGame(game.id(), new GameMessage(MessageType.GAME_UPDATE, game.id(), room.roomCode(), vo));
    }
}
