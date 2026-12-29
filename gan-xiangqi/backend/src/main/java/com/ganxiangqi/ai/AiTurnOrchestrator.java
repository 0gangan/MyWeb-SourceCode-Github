package com.ganxiangqi.ai;

import com.ganxiangqi.dto.GameVO;
import com.ganxiangqi.dto.MoveRequest;
import com.ganxiangqi.engine.Side;
import com.ganxiangqi.engine.XiangqiEngine;
import com.ganxiangqi.engine.XiangqiNotation;
import com.ganxiangqi.mapper.XqDataMapper;
import com.ganxiangqi.model.GameRecord;
import com.ganxiangqi.service.GameService;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * AI 回合调度器：锁外思考、每局串行、只落子最新版本。
 *
 * <p>同一棋局同时最多一个思考任务。玩家在 AI 思考期间悔棋或开始新的一手时，
 * 新版本号覆盖旧版本号；旧模型结果即使晚到也会在 GameService 的版本检查处被丢弃。</p>
 */
@Component
@Slf4j
public class AiTurnOrchestrator {

    private final GameService gameService;
    private final XqDataMapper mapper;
    private final AiPlayer aiPlayer;
    private final AiProperties props;
    private final ExecutorService executor;
    private final ConcurrentHashMap<Long, Integer> desired = new ConcurrentHashMap<>();
    private final Set<Long> inFlight = ConcurrentHashMap.newKeySet();

    @Autowired
    public AiTurnOrchestrator(GameService gameService, XqDataMapper mapper, AiPlayer aiPlayer,
                              AiProperties props) {
        this(gameService, mapper, aiPlayer, props, Executors.newFixedThreadPool(2, daemonThreadFactory()));
    }

    AiTurnOrchestrator(GameService gameService, XqDataMapper mapper, AiPlayer aiPlayer,
                       AiProperties props, ExecutorService executor) {
        this.gameService = gameService;
        this.mapper = mapper;
        this.aiPlayer = aiPlayer;
        this.props = props;
        this.executor = executor;
    }

    private static java.util.concurrent.ThreadFactory daemonThreadFactory() {
        AtomicInteger sequence = new AtomicInteger();
        return runnable -> {
            Thread thread = new Thread(runnable, "xiangqi-ai-" + sequence.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
    }

    @EventListener
    public void onAiTurn(AiTurnEvent event) {
        if (event != null && event.gameId() != null && event.aiUserId() != null
                && AiLevel.isAiId(event.aiUserId())) {
            request(event.gameId(), event.expectedMoveCount());
        }
    }

    /** 把某棋局标记为“希望 AI 在 expectedMoveCount 这一手之后行动”，后者覆盖前者。 */
    public void request(Long gameId, int expectedMoveCount) {
        if (gameId == null) {
            return;
        }
        desired.put(gameId, expectedMoveCount);
        drain();
    }

    private void drain() {
        for (Long gameId : desired.keySet()) {
            if (!inFlight.add(gameId)) {
                continue;
            }
            try {
                executor.submit(() -> runLoop(gameId));
            } catch (RejectedExecutionException ex) {
                inFlight.remove(gameId);
                log.debug("AI 调度线程池已关闭，忽略棋局 {}", gameId);
            }
        }
    }

    private void runLoop(Long gameId) {
        try {
            Integer expected;
            while ((expected = desired.remove(gameId)) != null) {
                try {
                    processTurn(gameId, expected);
                } catch (Exception ex) {
                    log.warn("AI 思考/落子失败（棋局 {}，{}）", gameId, ex.getClass().getSimpleName());
                }
            }
        } finally {
            inFlight.remove(gameId);
            if (desired.containsKey(gameId)) {
                drain();
            }
        }
    }

    /**
     * 读取最新快照、在锁外决定着法，并尝试按 expectedMoveCount 原子落子。
     *
     * @return 成功落子的新视图；过期、局面已变化或落子被拒绝时返回 null
     */
    GameVO processTurn(Long gameId, int expectedMoveCount) {
        long started = System.nanoTime();
        GameRecord game = mapper.findGameById(gameId);
        if (!isAiTurn(game, expectedMoveCount)) {
            return null;
        }
        String snapshotFen = game.boardFen();
        AiPlayer.Decision decision = aiPlayer.decide(game);
        if (decision == null || decision.move() == null) {
            return null;
        }
        long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
        long remaining = props.getMinThinkMillis() - elapsedMillis;
        if (remaining > 0) {
            try {
                Thread.sleep(remaining);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return null;
            }
        }
        // 休眠后再次确认局面没变，省去不必要的写锁和二次校验。
        GameRecord latest = mapper.findGameById(gameId);
        if (!isAiTurn(latest, expectedMoveCount) || !java.util.Objects.equals(snapshotFen, latest.boardFen())) {
            return null;
        }
        String notation = XiangqiNotation.describe(XiangqiEngine.parseFen(latest.boardFen()), decision.move());
        GameVO vo = gameService.aiMove(gameId, latest.blackUserId(), toRequest(decision.move()),
                expectedMoveCount, snapshotFen);
        if (vo != null) {
            log.info("AI 落子：棋局 {}，{}（{}）", gameId, notation, decision.llm() ? "LangChain4j" : "本地棋力引擎");
        }
        return vo;
    }

    private static MoveRequest toRequest(com.ganxiangqi.engine.XiangqiMove move) {
        return new MoveRequest(move.fromRow(), move.fromCol(), move.toRow(), move.toCol());
    }

    private static boolean isAiTurn(GameRecord game, int expectedMoveCount) {
        return game != null
                && GameRecord.STATUS_PLAYING.equals(game.status())
                && game.undoRequestUserId() == null
                && game.moveCount() == expectedMoveCount
                && Side.BLACK.name().equals(game.sideToMove())
                && AiLevel.isAiId(game.blackUserId());
    }

    /**
     * 进程重启/瞬时故障后的自愈：扫描所有“轮到黑方 AI”的进行中对局并重新调度。
     * desired/inFlight 去重，不会重复启动思考任务。
     */
    @Scheduled(fixedDelayString = "${xiangqi.ai.recover-interval-ms:3000}",
            initialDelayString = "${xiangqi.ai.recover-initial-delay-ms:3000}")
    public void recoverPending() {
        try {
            for (GameRecord game : mapper.listActiveAiGames()) {
                if (isAiTurn(game, game.moveCount())) {
                    request(game.id(), game.moveCount());
                }
            }
        } catch (RuntimeException ex) {
            log.warn("AI 回合恢复扫描失败（{}）", ex.getClass().getSimpleName());
        }
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
    }
}
