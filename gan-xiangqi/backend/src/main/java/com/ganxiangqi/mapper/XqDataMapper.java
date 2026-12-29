package com.ganxiangqi.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ganxiangqi.entity.XqGame;
import com.ganxiangqi.entity.XqMove;
import com.ganxiangqi.entity.XqRoom;
import com.ganxiangqi.model.GameRecord;
import com.ganxiangqi.model.MoveRecord;
import com.ganxiangqi.model.RoomRecord;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

/**
 * 中国象棋 domain 的聚合数据访问（xq_room / xq_game / xq_move）。
 *
 * <p>组合 MyBatis-Plus 的表级 mapper（XqRoomMapper / XqGameMapper / XqMoveMapper），
 * 统一做实体与不可变 record（RoomRecord / GameRecord / MoveRecord）之间的转换。
 * 命名用 DataMapper 表示“聚合数据访问组件”，区别于直接继承 BaseMapper 的表级 Mapper。</p>
 */
@Component
@RequiredArgsConstructor
public class XqDataMapper {

    private final XqRoomMapper roomMapper;
    private final XqGameMapper gameMapper;
    private final XqMoveMapper moveMapper;

    // ==================== 房间 ====================

    public long insertRoom(RoomRecord room) {
        XqRoom entity = toRoomEntity(room);
        roomMapper.insert(entity);
        return Objects.requireNonNull(entity.getId(), "数据库未返回自增主键").longValue();
    }

    public RoomRecord findRoomById(Long id) {
        if (id == null) {
            return null;
        }
        return toRoomRecord(roomMapper.selectById(id));
    }

    public RoomRecord findRoomByCode(String roomCode) {
        return toRoomRecord(roomMapper.selectOne(
                new LambdaQueryWrapper<XqRoom>().eq(XqRoom::getRoomCode, roomCode)));
    }

    public boolean roomCodeExists(String roomCode) {
        Long count = roomMapper.selectCount(
                new LambdaQueryWrapper<XqRoom>().eq(XqRoom::getRoomCode, roomCode));
        return count != null && count > 0;
    }

    public void updateRoom(RoomRecord room) {
        roomMapper.updateById(toRoomEntity(room));
    }

    public void deleteRoom(Long id) {
        roomMapper.deleteById(id);
    }

    // ==================== 对局 ====================

    public long insertGame(GameRecord game) {
        XqGame entity = toGameEntity(game);
        gameMapper.insert(entity);
        return Objects.requireNonNull(entity.getId(), "数据库未返回自增主键").longValue();
    }

    public GameRecord findGameById(Long id) {
        if (id == null) {
            return null;
        }
        return toGameRecord(gameMapper.selectById(id));
    }

    /** AI 回合恢复扫描：所有轮到黑方 AI、仍在进行且没有待处理悔棋的对局。 */
    public List<GameRecord> listActiveAiGames() {
        return gameMapper.selectList(new LambdaQueryWrapper<XqGame>()
                        .eq(XqGame::getStatus, GameRecord.STATUS_PLAYING)
                        .eq(XqGame::getSideToMove, "BLACK")
                        .lt(XqGame::getBlackUserId, 0L)
                        .isNull(XqGame::getUndoRequestUserId))
                .stream()
                .map(XqDataMapper::toGameRecord)
                .toList();
    }

    public void updateGame(GameRecord game) {
        gameMapper.updateById(toGameEntity(game));
    }

    // ==================== 棋谱 ====================

    public void insertMove(MoveRecord move) {
        moveMapper.insert(toMoveEntity(move));
    }

    public List<MoveRecord> listMoves(Long gameId) {
        return moveMapper.selectList(new LambdaQueryWrapper<XqMove>()
                        .eq(XqMove::getGameId, gameId)
                        .orderByAsc(XqMove::getMoveNo))
                .stream()
                .map(XqDataMapper::toMoveRecord)
                .toList();
    }

    /** 悔棋生效后删除被撤回的棋谱，只保留 moveNo <= keepMoveNo 的记录。 */
    public void deleteMovesAfter(Long gameId, int keepMoveNo) {
        moveMapper.delete(new LambdaQueryWrapper<XqMove>()
                .eq(XqMove::getGameId, gameId)
                .gt(XqMove::getMoveNo, keepMoveNo));
    }

    // ==================== record <-> entity 映射 ====================

    private static RoomRecord toRoomRecord(XqRoom e) {
        if (e == null) {
            return null;
        }
        return new RoomRecord(
                e.getId(),
                e.getRoomCode(),
                e.getHostId(),
                e.getRedUserId(),
                e.getBlackUserId(),
                e.getStatus() == null ? RoomRecord.STATUS_WAITING : e.getStatus(),
                e.getGameId(),
                e.getCreatedAt(),
                e.getUpdatedAt()
        );
    }

    private static XqRoom toRoomEntity(RoomRecord r) {
        XqRoom e = new XqRoom();
        e.setId(r.id());
        e.setRoomCode(r.roomCode());
        e.setHostId(r.hostId());
        e.setRedUserId(r.redUserId());
        e.setBlackUserId(r.blackUserId());
        e.setStatus(r.status());
        e.setGameId(r.gameId());
        e.setCreatedAt(r.createdAt());
        e.setUpdatedAt(r.updatedAt());
        return e;
    }

    private static GameRecord toGameRecord(XqGame e) {
        if (e == null) {
            return null;
        }
        return new GameRecord(
                e.getId(),
                e.getRoomId(),
                e.getRedUserId(),
                e.getBlackUserId(),
                e.getBoardFen(),
                e.getSideToMove(),
                e.getStatus(),
                e.getResultReason(),
                e.getWinnerUserId(),
                e.getMoveCount() == null ? 0 : e.getMoveCount(),
                e.getNoCapturePlies() == null ? 0 : e.getNoCapturePlies(),
                e.getLastFromRow(),
                e.getLastFromCol(),
                e.getLastToRow(),
                e.getLastToCol(),
                e.getCreatedAt(),
                e.getUpdatedAt(),
                e.getEndedAt(),
                e.getUndoRequestUserId()
        );
    }

    private static XqGame toGameEntity(GameRecord r) {
        XqGame e = new XqGame();
        e.setId(r.id());
        e.setRoomId(r.roomId());
        e.setRedUserId(r.redUserId());
        e.setBlackUserId(r.blackUserId());
        e.setBoardFen(r.boardFen());
        e.setSideToMove(r.sideToMove());
        e.setStatus(r.status());
        e.setResultReason(r.resultReason());
        e.setWinnerUserId(r.winnerUserId());
        e.setMoveCount(r.moveCount());
        e.setNoCapturePlies(r.noCapturePlies());
        e.setLastFromRow(r.lastFromRow());
        e.setLastFromCol(r.lastFromCol());
        e.setLastToRow(r.lastToRow());
        e.setLastToCol(r.lastToCol());
        e.setCreatedAt(r.createdAt());
        e.setUpdatedAt(r.updatedAt());
        e.setEndedAt(r.endedAt());
        e.setUndoRequestUserId(r.undoRequestUserId());
        return e;
    }

    private static MoveRecord toMoveRecord(XqMove e) {
        return new MoveRecord(
                e.getId(),
                e.getGameId(),
                e.getMoveNo(),
                e.getUserId(),
                e.getSide(),
                e.getPiece(),
                e.getCaptured(),
                e.getFromRow(),
                e.getFromCol(),
                e.getToRow(),
                e.getToCol(),
                e.getNotation(),
                e.getFenAfter(),
                e.getCreatedAt()
        );
    }

    private static XqMove toMoveEntity(MoveRecord r) {
        XqMove e = new XqMove();
        e.setId(r.id());
        e.setGameId(r.gameId());
        e.setMoveNo(r.moveNo());
        e.setUserId(r.userId());
        e.setSide(r.side());
        e.setPiece(r.piece());
        e.setCaptured(r.captured());
        e.setFromRow(r.fromRow());
        e.setFromCol(r.fromCol());
        e.setToRow(r.toRow());
        e.setToCol(r.toCol());
        e.setNotation(r.notation());
        e.setFenAfter(r.fenAfter());
        e.setCreatedAt(r.createdAt());
        return e;
    }
}
