package com.ganxiangqi.ai;

import com.ganxiangqi.engine.Side;
import com.ganxiangqi.engine.XiangqiEngine;
import com.ganxiangqi.engine.XiangqiMove;
import com.ganxiangqi.mapper.XqDataMapper;
import com.ganxiangqi.model.GameRecord;
import com.ganxiangqi.model.MoveRecord;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * AI 棋手决策：优先让 LangChain4j 大模型在合法着法中选子，失败或未配置时使用本地棋力引擎。
 */
@Component
@RequiredArgsConstructor
public class AiPlayer {

    private final LangChainMoveAdvisor advisor;
    private final LocalChessEngine localEngine;
    private final XqDataMapper mapper;

    public Decision decide(GameRecord game) {
        if (game == null || !AiLevel.isAiId(game.blackUserId())) {
            throw new IllegalArgumentException("该对局没有 AI 棋手");
        }
        Side side = Side.BLACK;
        char[][] board = XiangqiEngine.parseFen(game.boardFen());
        List<MoveRecord> history = mapper.listMoves(game.id());
        List<XiangqiMove> legal = XiangqiEngine.legalMoves(board, side);
        if (legal.isEmpty()) {
            throw new IllegalStateException("AI 当前没有合法着法");
        }

        Optional<LangChainMoveAdvisor.Decision> llm = advisor.suggest(board, side, legal, history);
        if (llm.isPresent()) {
            return new Decision(llm.get().move(), true, llm.get().comment());
        }
        AiLevel level = AiLevel.fromUserId(game.blackUserId());
        XiangqiMove move = localEngine.chooseMove(board, side, level == null ? AiLevel.DEFAULT : level)
                .orElseThrow(() -> new IllegalStateException("本地棋力引擎没有返回合法着法"));
        return new Decision(move, false, "");
    }

    public record Decision(XiangqiMove move, boolean llm, String comment) {
    }
}
