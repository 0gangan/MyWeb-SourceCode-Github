package com.ganxiangqi.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ganxiangqi.engine.Side;
import com.ganxiangqi.engine.XiangqiEngine;
import com.ganxiangqi.engine.XiangqiMove;
import com.ganxiangqi.engine.XiangqiNotation;
import com.ganxiangqi.model.MoveRecord;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 用 LangChain4j AI Service 从合法着法中选棋。
 *
 * <p>模型只负责“选编号 + 一句棋理”；坐标、规则和最终合法性始终由本地引擎裁决。
 * 任何超时、网络错误、非法输出都只返回 empty，由本地搜索兜底，绝不影响对局状态。</p>
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class LangChainMoveAdvisor {

    private static final Pattern MOVE_TAG = Pattern.compile("(?i)M0*(\\d{1,3})");
    private static final int MAX_COMMENT_LENGTH = 80;

    private final XiangqiAiAssistant assistant;
    private final ObjectMapper objectMapper;
    private final AiProperties props;

    public boolean isAvailable() {
        return props.hasLlmKey();
    }

    public Optional<Decision> suggest(char[][] board, Side side, List<XiangqiMove> legal,
                                      List<MoveRecord> history) {
        if (!isAvailable() || legal == null || legal.isEmpty()) {
            return Optional.empty();
        }
        try {
            String raw = assistant.chooseMove(buildPrompt(board, side, legal, history));
            if (raw == null || raw.isBlank()) {
                log.warn("LangChain4j 返回空着法，回退本地棋力引擎");
                return Optional.empty();
            }
            // 正常路径是纯 JSON；兼容模型在 JSON 外包一层 ``` 代码块。
            // 若模型只回了一段带 M03 编号的自然语言，则跳过 JSON 解析，直接用文本中的编号容错。
            String json = extractJsonObject(raw);
            JsonNode root = null;
            if (json.startsWith("{") && json.endsWith("}")) {
                root = objectMapper.readTree(json);
            }
            String comment = root != null && root.path("comment").isTextual() ? root.path("comment").asText() : "";
            String moveId = root == null ? "" : root.path("moveId").asText("");
            int index = parseMoveIndex(moveId, raw, legal.size());
            if (index < 0) {
                log.warn("LangChain4j 返回了列表外的着法编号，回退本地棋力引擎");
                return Optional.empty();
            }
            return Optional.of(new Decision(legal.get(index), sanitizeComment(comment)));
        } catch (Exception ex) {
            // 不记录异常正文/请求头，避免密钥或用户局面被带入日志。
            log.warn("LangChain4j 选子暂不可用（{}），回退本地棋力引擎", ex.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    private String buildPrompt(char[][] board, Side side, List<XiangqiMove> legal,
                               List<MoveRecord> history) {
        StringBuilder prompt = new StringBuilder(2048);
        prompt.append("本局你执").append(side == Side.BLACK ? "黑方（后手）" : "红方（先手）").append("。\n");
        prompt.append("当前盘面 FEN：").append(XiangqiEngine.toFen(board)).append('\n');
        prompt.append("上一步：").append(lastMoveText(history)).append('\n');
        prompt.append("最近棋谱：");
        if (history == null || history.isEmpty()) {
            prompt.append("无");
        } else {
            int from = Math.max(0, history.size() - 12);
            for (int i = from; i < history.size(); i++) {
                if (i > from) {
                    prompt.append('；');
                }
                prompt.append(history.get(i).notation());
            }
        }
        prompt.append("\n\n合法着法列表（moveId | 记谱 | 起点->终点 | 棋子/吃子）：\n");
        for (int i = 0; i < legal.size(); i++) {
            XiangqiMove move = legal.get(i);
            String format = String.format(Locale.ROOT, "M%02d | %s | (%d,%d)->(%d,%d) | %s%s",
                    i + 1, XiangqiNotation.describe(board, move),
                    move.fromRow(), move.fromCol(), move.toRow(), move.toCol(),
                    pieceName(move.piece()),
                    move.captured() == 0 ? "" : "吃" + pieceName(move.captured()));
            prompt.append(format).append('\n');
        }
        prompt.append("\n请从以上").append(legal.size())
                .append("个合法着法中选出最优的一手。只返回 JSON：{\"moveId\":\"M01\",\"comment\":\"简短棋理\"}。");
        return prompt.toString();
    }

    private static String lastMoveText(List<MoveRecord> history) {
        if (history == null || history.isEmpty()) {
            return "无（当前是开局第一手）";
        }
        MoveRecord last = history.get(history.size() - 1);
        return (Side.RED.name().equals(last.side()) ? "红方 " : "黑方 ") + last.notation();
    }

    private static String pieceName(char piece) {
        return switch (piece) {
            case 'K', 'k' -> "帅/将";
            case 'A', 'a' -> "仕/士";
            case 'B', 'b' -> "相/象";
            case 'N', 'n' -> "马";
            case 'R', 'r' -> "车";
            case 'C', 'c' -> "炮";
            case 'P', 'p' -> "兵/卒";
            default -> String.valueOf(piece);
        };
    }

    private static String extractJsonObject(String raw) {
        int start = raw.indexOf('{');
        int end = raw.lastIndexOf('}');
        return start >= 0 && end > start ? raw.substring(start, end + 1) : raw.trim();
    }

    /** @return 0-based legal index，非法或越界返回 -1。 */
    private static int parseMoveIndex(String moveId, String raw, int legalSize) {
        String value = moveId == null ? "" : moveId.trim().toUpperCase(Locale.ROOT);
        String digits = value.startsWith("M") ? value.substring(1) : value;
        Integer oneBased = parsePositive(digits);
        if (oneBased == null) {
            // 容错：模型只给出编号文本或附带少量说明。
            Matcher matcher = MOVE_TAG.matcher(raw);
            if (matcher.find()) {
                oneBased = parsePositive(matcher.group(1));
            }
        }
        if (oneBased == null || oneBased < 1 || oneBased > legalSize) {
            return -1;
        }
        return oneBased - 1;
    }

    private static Integer parsePositive(String digits) {
        if (digits == null || digits.isBlank() || digits.length() > 6) {
            return null;
        }
        for (int i = 0; i < digits.length(); i++) {
            if (!Character.isDigit(digits.charAt(i))) {
                return null;
            }
        }
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String sanitizeComment(String comment) {
        if (comment == null) {
            return "";
        }
        String cleaned = comment.replaceAll("[\\p{Cntrl}\\u0000-\\u001F]+", " ").trim();
        if (cleaned.length() > MAX_COMMENT_LENGTH) {
            return cleaned.substring(0, MAX_COMMENT_LENGTH) + "…";
        }
        return cleaned;
    }

    public record Decision(XiangqiMove move, String comment) {
    }
}
