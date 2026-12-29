package com.gancoldher.engine;

import com.gancoldher.common.BusinessException;
import org.springframework.stereotype.Component;
import com.gancoldher.engine.GameState.CardInstance;
import com.gancoldher.engine.GameState.FlowState;
import com.gancoldher.engine.GameState.HarmonyCard;
import com.gancoldher.engine.GameState.IdentityReveal;
import com.gancoldher.engine.GameState.LogEntry;
import com.gancoldher.engine.GameState.Note;
import com.gancoldher.engine.GameState.PlayerState;
import com.gancoldher.engine.GameState.Prompt;
import com.gancoldher.engine.GameState.RevealedCard;
import com.gancoldher.engine.GameState.Result;
import com.gancoldher.engine.GameState.SuspicionResult;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 《冰冷的她在醒来之前》的权威规则引擎。
 *
 * <p>不依赖 Spring / 数据库，只修改传入的 {@link GameState}。房间服务负责加锁、持久化和广播。
 * 所有玩家可见性过滤都在 RoomService 完成，这里保留完整暗牌信息用于结算。</p>
 */
@Component
public class ColdherEngine {

    public static final int MIN_SEATS = 3;
    public static final int MAX_SEATS = 6;
    public static final String PHASE_WAITING = GameState.WAITING;
    public static final String PHASE_PLAYING = GameState.PLAYING;
    public static final String PHASE_FINISHED = GameState.FINISHED;

    // ==================== 大厅 ====================

    public GameState createLobby(int seats, long hostId, String hostName) {
        if (seats < MIN_SEATS || seats > MAX_SEATS) {
            throw new BusinessException("玩家人数必须为 3–6 人");
        }
        GameState state = new GameState();
        state.setSeats(seats);
        state.setHostId(hostId);
        state.setStatus(GameState.WAITING);
        addHuman(state, hostId, hostName);
        return state;
    }

    public PlayerState addHuman(GameState state, long userId, String name) {
        requireWaiting(state);
        PlayerState existing = playerById(state, userId);
        if (existing != null) {
            return existing;
        }
        if (state.getPlayers().size() >= state.getSeats()) {
            throw new BusinessException("牌桌已经坐满");
        }
        PlayerState player = new PlayerState();
        player.setId(userId);
        player.setName(safeName(name, "旅人"));
        player.setSeat(firstEmptySeat(state));
        state.getPlayers().add(player);
        state.getPlayers().sort(Comparator.comparingInt(PlayerState::getSeat));
        return player;
    }

    public PlayerState addBot(GameState state, String name) {
        requireWaiting(state);
        if (state.getPlayers().size() >= state.getSeats()) {
            throw new BusinessException("牌桌已经坐满");
        }
        int seat = firstEmptySeat(state);
        PlayerState bot = new PlayerState();
        bot.setId(-1000L - seat);
        bot.setName(safeName(name, "白鸦"));
        bot.setSeat(seat);
        bot.setBot(true);
        state.getPlayers().add(bot);
        state.getPlayers().sort(Comparator.comparingInt(PlayerState::getSeat));
        return bot;
    }

    public boolean removePlayer(GameState state, long playerId) {
        requireWaiting(state);
        PlayerState found = playerById(state, playerId);
        if (found == null) {
            return false;
        }
        state.getPlayers().remove(found);
        if (state.getHostId() == playerId) {
            PlayerState nextHost = state.getPlayers().stream()
                    .filter(p -> !p.isBot())
                    .min(Comparator.comparingInt(PlayerState::getSeat))
                    .orElse(null);
            state.setHostId(nextHost == null ? 0L : nextHost.getId());
        }
        return true;
    }

    public void start(GameState state, Random random) {
        requireWaiting(state);
        if (state.getPlayers().size() != state.getSeats()) {
            throw new BusinessException("还有空位，请等待玩家加入或补入 AI");
        }
        beginGame(state, random);
    }

    /** 已结束牌局原座再开一局。 */
    public void rematch(GameState state, Random random) {
        if (!GameState.FINISHED.equals(state.getStatus())) {
            throw new BusinessException("只有已结束的牌局才能再开一局");
        }
        beginGame(state, random);
    }

    private void beginGame(GameState state, Random random) {
        state.getPlayers().sort(Comparator.comparingInt(PlayerState::getSeat));
        state.setStatus(GameState.PLAYING);
        state.setRound(1);
        state.setSeq(0);
        state.setCardSeq(0);
        state.setCurrentSeat(-1);
        state.setHarmony(new ArrayList<>());
        state.setPrompts(new ArrayList<>());
        state.setFlow(null);
        state.setLogs(new ArrayList<>());
        state.setResult(null);
        for (PlayerState p : state.getPlayers()) {
            p.setHand(new ArrayList<>());
            p.setPlayed(new ArrayList<>());
            p.setSuspicion(new ArrayList<>());
            p.setLocked(false);
            p.setNotes(new ArrayList<>());
        }

        List<CardInstance> deck = buildDeck(state);
        Collections.shuffle(deck, random);
        int count = state.getPlayers().size();
        for (int i = 0; i < deck.size(); i++) {
            state.getPlayers().get(i % count).getHand().add(deck.get(i));
        }
        int perPlayer = deck.size() / count;
        log(state, "system", "夜幕降临，" + count + " 人局。每人 " + perPlayer + " 张身份牌，遗体处理目标为 "
                + targetFor(state.getSeats()) + "。");

        PlayerState first = state.getPlayers().stream()
                .filter(p -> containsType(p.getHand(), CardType.PRESIDENT))
                .findFirst()
                .orElse(state.getPlayers().get(0));
        state.setCurrentSeat(first.getSeat());
        log(state, "system", "持有【学生会长】的「" + first.getName() + "」先手。");
        logTurnHeader(state);
        touch(state);
    }

    public static int targetFor(int seats) {
        return 12 - seats;
    }

    private List<CardInstance> buildDeck(GameState state) {
        int seats = state.getSeats();
        List<CardInstance> deck = new ArrayList<>();
        for (CardType type : CardType.values()) {
            int copies = copiesFor(seats, type);
            for (int i = 0; i < copies; i++) {
                CardInstance card = new CardInstance();
                card.setType(type.name());
                state.setCardSeq(state.getCardSeq() + 1);
                card.setId("c" + state.getCardSeq());
                deck.add(card);
            }
        }
        Collections.shuffle(deck);
        return deck;
    }

    /**
     * 官方牌堆调整：4/6 人局各移除 1 张图书委员；5 人局使用全部 25 张；
     * 3 人局移除共犯者、秀才、风纪委员、图书委员、大小姐、新闻部、归家部各 1 张，共 18 张。
     */
    public static int copiesFor(int seats, CardType type) {
        int copies = type.copies();
        if ((seats == 4 || seats == 6) && type == CardType.LIBRARY) {
            copies -= 1;
        }
        if (seats == 3 && Set.of(CardType.ACCOMPLICE, CardType.SCHOLAR, CardType.DISCIPLINE,
                CardType.LIBRARY, CardType.LADY, CardType.NEWS, CardType.HOMEWARD).contains(type)) {
            copies -= 1;
        }
        return copies;
    }

    public static int deckSizeFor(int seats) {
        int total = 0;
        for (CardType type : CardType.values()) {
            total += copiesFor(seats, type);
        }
        return total;
    }

    // ==================== 玩家行动 ====================

    /**
     * 当前回合玩家打出一张手牌。
     *
     * @param action FACE_UP 正面使用；HARMONY 背面放入遗体处理区；SUSPICION 背面指向另一名玩家
     */
    public void action(GameState state, long userId, String cardId, String action, Long targetId, Random random) {
        requirePlaying(state);
        if (!state.getPrompts().isEmpty() || state.getFlow() != null) {
            throw new BusinessException("请先完成当前的私密选择");
        }
        PlayerState actor = currentPlayer(state);
        if (actor == null || actor.getId() != userId) {
            throw new BusinessException("现在还没有轮到你行动");
        }
        CardInstance card = findCard(actor.getHand(), cardId);
        if (card == null) {
            throw new BusinessException("这张牌不在你的手牌中");
        }
        String act = action == null ? "" : action.trim().toUpperCase(Locale.ROOT);
        switch (act) {
            case "FACE_UP" -> faceUp(state, actor, card, random);
            case "HARMONY" -> {
                actor.getHand().remove(card);
                putIntoHarmony(state, card, actor);
                log(state, "action", "「" + actor.getName() + "」将 1 张手牌背面置于遗体处理区。");
                finishAction(state);
            }
            case "SUSPICION" -> {
                PlayerState target = playerById(state, targetId == null ? 0L : targetId);
                if (target == null) {
                    throw new BusinessException("请选择一名玩家放置疑惑牌");
                }
                if (target.getId() == actor.getId()) {
                    throw new BusinessException("疑惑牌必须指向另一名玩家");
                }
                actor.getHand().remove(card);
                target.getSuspicion().add(card);
                log(state, "action", "「" + actor.getName() + "」对「" + target.getName() + "」打出一张背面疑惑牌。");
                finishAction(state);
            }
            default -> throw new BusinessException("未知的行动类型");
        }
    }

    private void faceUp(GameState state, PlayerState actor, CardInstance card, Random random) {
        CardType type = typeOf(card);
        if (type == CardType.CULPRIT) {
            throw new BusinessException("【犯人】不能正面或背面主动打出，只能因其他卡牌能力而移动");
        }
        actor.getHand().remove(card);
        actor.getPlayed().add(card);
        log(state, "action", "「" + actor.getName() + "」正面打出【" + type.displayName() + "】。");
        boolean waiting = activateFaceUp(state, actor, type, random);
        if (!waiting) {
            finishAction(state);
        } else {
            touch(state);
        }
    }

    private boolean activateFaceUp(GameState state, PlayerState actor, CardType type, Random random) {
        switch (type) {
            case ACCOMPLICE -> {
                List<Map<String, Object>> sources = new ArrayList<>();
                for (PlayerState p : state.getPlayers().stream()
                        .sorted(Comparator.comparingInt(PlayerState::getSeat)).toList()) {
                    if (!p.getSuspicion().isEmpty()) {
                        Map<String, Object> item = new LinkedHashMap<>();
                        item.put("id", p.getId());
                        item.put("name", p.getName());
                        item.put("count", p.getSuspicion().size());
                        sources.add(item);
                    }
                }
                if (sources.isEmpty()) {
                    log(state, "skill", "场上没有疑惑牌，【共犯者】的效果空过。");
                    return false;
                }
                FlowState flow = new FlowState();
                flow.setKind("ACCOMPLICE");
                flow.setActorId(actor.getId());
                state.setFlow(flow);
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("sources", sources);
                addPrompt(state, actor.getId(), "accomplice_choose", "共犯者 · 转移疑惑",
                        "选择一名拥有疑惑牌的玩家、他面前的一张牌背位置，以及另一名接收这张疑惑牌的玩家。", data);
                return true;
            }
            case COMMITTEE -> {
                List<Long> targets = otherPlayers(state, actor).stream()
                        .filter(p -> !p.isLocked() && p.getHand().size() >= 2)
                        .map(PlayerState::getId)
                        .collect(Collectors.toCollection(ArrayList::new));
                if (targets.isEmpty()) {
                    log(state, "skill", "没有可以交换手牌的对象，【班委】的效果空过。");
                    return false;
                }
                FlowState flow = new FlowState();
                flow.setKind("COMMITTEE");
                flow.setActorId(actor.getId());
                state.setFlow(flow);
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("targets", targets);
                data.put("cards", ids(actor.getHand()));
                addPrompt(state, actor.getId(), "committee_choose", "班委 · 选择交换对象",
                        "选择另一名玩家，再选中自己的 1 张手牌。对方也会秘密选 1 张，然后双方背面交换。", data);
                return true;
            }
            case SCHOLAR -> {
                List<PlayerState> candidates = otherPlayers(state, actor).stream()
                        .filter(p -> containsType(p.getHand(), CardType.CULPRIT) || containsType(p.getHand(), CardType.ALIEN))
                        .toList();
                if (candidates.isEmpty()) {
                    note(state, actor, "你闭眼询问后睁开眼：没有任何人向你伸舌示意。");
                    log(state, "skill", "「秀才」环视四周，没有人示意。");
                    return false;
                }
                FlowState flow = new FlowState();
                flow.setKind("SCHOLAR");
                flow.setActorId(actor.getId());
                List<Long> expected = new ArrayList<>();
                for (PlayerState candidate : candidates) {
                    expected.add(candidate.getId());
                }
                flow.setExpected(expected);
                state.setFlow(flow);
                for (PlayerState candidate : candidates) {
                    boolean culprit = containsType(candidate.getHand(), CardType.CULPRIT);
                    Map<String, Object> data = new LinkedHashMap<>();
                    data.put("mandatory", culprit);
                    data.put("reason", culprit ? "犯人" : "外星人");
                    if (culprit) {
                        addPrompt(state, candidate.getId(), "scholar_signal", "秀才 · 犯人示意",
                                "所有人正闭眼。你持有【犯人】，请伸舌示意。", data);
                    } else {
                        addPrompt(state, candidate.getId(), "scholar_signal", "秀才 · 要伪装成犯人吗",
                                "所有人正闭眼。你持有【外星人】，可以选择伸舌伪装成犯人，也可以保持沉默。", data);
                    }
                }
                log(state, "skill", "所有人闭眼，等待有人向「秀才」示意……");
                return true;
            }
            case DISCIPLINE -> {
                List<Long> targets = otherPlayers(state, actor).stream()
                        .filter(p -> !p.isLocked() && !p.getHand().isEmpty())
                        .map(PlayerState::getId)
                        .collect(Collectors.toCollection(ArrayList::new));
                if (targets.isEmpty()) {
                    log(state, "skill", "没有可以查看手牌的玩家，【风纪委员】的效果空过。");
                    return false;
                }
                FlowState flow = new FlowState();
                flow.setKind("DISCIPLINE");
                flow.setActorId(actor.getId());
                state.setFlow(flow);
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("targets", targets);
                addPrompt(state, actor.getId(), "discipline_target", "风纪委员 · 查看手牌",
                        "选择一名其他玩家，查看他当前的全部手牌（已锁定的身份牌不可查看）。", data);
                return true;
            }
            case HEALTH -> {
                List<Map<String, Object>> targets = new ArrayList<>();
                for (PlayerState p : otherPlayers(state, actor)) {
                    if (containsType(p.getHand(), CardType.HEALTH) || containsType(p.getPlayed(), CardType.HEALTH)) {
                        continue;
                    }
                    if (p.getPlayed().isEmpty()) {
                        continue;
                    }
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", p.getId());
                    item.put("name", p.getName());
                    List<Map<String, Object>> cards = new ArrayList<>();
                    for (CardInstance c : p.getPlayed()) {
                        cards.add(cardInfo(c));
                    }
                    item.put("cards", cards);
                    targets.add(item);
                }
                if (targets.isEmpty()) {
                    log(state, "skill", "没有符合条件的正面牌，【保健委员】的效果空过。");
                    return false;
                }
                FlowState flow = new FlowState();
                flow.setKind("HEALTH");
                flow.setActorId(actor.getId());
                state.setFlow(flow);
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("targets", targets);
                addPrompt(state, actor.getId(), "health_choose", "保健委员 · 取走一张正面牌",
                        "从一名非保健委员玩家的面前，选择 1 张正面打出的牌加入自己的手牌。", data);
                return true;
            }
            case LADY -> {
                List<Long> targets = otherPlayers(state, actor).stream()
                        .filter(p -> !p.isLocked() && p.getHand().size() >= 2)
                        .map(PlayerState::getId)
                        .collect(Collectors.toCollection(ArrayList::new));
                if (targets.isEmpty()) {
                    log(state, "skill", "没有可以抽取手牌的对象，【大小姐】的效果空过。");
                    return false;
                }
                FlowState flow = new FlowState();
                flow.setKind("LADY");
                flow.setActorId(actor.getId());
                state.setFlow(flow);
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("targets", targets);
                addPrompt(state, actor.getId(), "lady_choose", "大小姐 · 选择抽取对象",
                        "选择另一名未锁定且有至少 2 张手牌的玩家，随机抽取他 1 张手牌，随后你需要交还 1 张。", data);
                return true;
            }
            case LIBRARY -> {
                if (state.getHarmony().isEmpty()) {
                    note(state, actor, "你查看了遗体处理区：里面是空的。");
                } else {
                    StringBuilder sb = new StringBuilder("你查看了遗体处理区（按牌序）：");
                    for (int i = 0; i < state.getHarmony().size(); i++) {
                        HarmonyCard hc = state.getHarmony().get(i);
                        CardType t = typeOf(hc.getCard());
                        if (i > 0) {
                            sb.append("；");
                        }
                        sb.append(i + 1).append(".【").append(t.displayName()).append("】MP ").append(t.mp())
                                .append("（").append(hc.getOwnerName()).append(" 放入）");
                    }
                    sb.append("。");
                    note(state, actor, sb.toString());
                }
                log(state, "skill", "「图书委员」查看了遗体处理区的全部牌序。");
                return false;
            }
            case NEWS -> {
                List<PlayerState> eligible = state.getPlayers().stream()
                        .filter(p -> !p.isLocked() && p.getHand().size() >= 2)
                        .sorted(Comparator.comparingInt(PlayerState::getSeat))
                        .toList();
                if (eligible.size() <= 1) {
                    log(state, "skill", "可以传牌的玩家不足两名，【新闻部】的效果空过。");
                    return false;
                }
                FlowState flow = new FlowState();
                flow.setKind("NEWS");
                flow.setActorId(actor.getId());
                flow.setExpected(eligible.stream().map(PlayerState::getId).collect(Collectors.toCollection(ArrayList::new)));
                state.setFlow(flow);
                log(state, "skill", "「新闻部」发动：所有人同时选择 1 张手牌，秘密传给左手边玩家。");
                for (int i = 0; i < eligible.size(); i++) {
                    PlayerState sender = eligible.get(i);
                    PlayerState next = eligible.get((i + 1) % eligible.size());
                    Map<String, Object> data = new LinkedHashMap<>();
                    data.put("cards", ids(sender.getHand()));
                    data.put("nextName", next.getName());
                    addPrompt(state, sender.getId(), "news_pass", "新闻部 · 秘密传牌",
                            "请选择 1 张手牌背面传给左手边的「" + next.getName() + "」。其他人也会同时选择。", data);
                }
                return true;
            }
            case HOMEWARD -> {
                if (state.getHarmony().isEmpty()) {
                    log(state, "skill", "遗体处理区没有牌，【归家部】的效果空过。");
                    return false;
                }
                FlowState flow = new FlowState();
                flow.setKind("HOMEWARD");
                flow.setActorId(actor.getId());
                state.setFlow(flow);
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("zone", zoneInfo(state));
                data.put("cards", ids(actor.getHand()));
                addPrompt(state, actor.getId(), "homeward_swap", "归家部 · 交换一张牌",
                        "选择遗体处理区中的 1 张牌，再选择自己的 1 张手牌，两者背面交换且位置不变。", data);
                return true;
            }
            case INFECTED -> log(state, "skill", "【感染者】潜伏在场上，将在「" + actor.getName() + "」下回合开始时尝试回收 1 张牌。");
            case ALIEN -> log(state, "skill", "【外星人】正面打出时没有额外效果。");
            case PRESIDENT -> log(state, "skill", "【学生会长】正面打出时没有额外效果。");
            default -> log(state, "skill", "这张牌正面打出时没有额外效果。");
        }
        return false;
    }

    // ==================== 私密选择 / 技能结算 ====================

    public void submitPrompt(GameState state, long userId, String promptId, Map<String, Object> answer, Random random) {
        requirePlaying(state);
        Prompt prompt = state.getPrompts().stream()
                .filter(p -> p.getId().equals(promptId))
                .findFirst()
                .orElseThrow(() -> new BusinessException("这个私密选择已经失效"));
        if (prompt.getPlayerId() != userId) {
            throw new BusinessException("这不是属于你的私密选择");
        }
        FlowState flow = state.getFlow();
        if (flow == null) {
            throw new BusinessException("当前没有正在结算的技能");
        }
        Map<String, Object> a = answer == null ? Map.of() : answer;
        switch (prompt.getKind()) {
            case "accomplice_choose" -> onAccompliceChoose(state, prompt, flow, a);
            case "committee_choose" -> onCommitteeChoose(state, prompt, flow, a);
            case "committee_target" -> onCommitteeTarget(state, prompt, flow, a);
            case "scholar_signal" -> onScholarSignal(state, prompt, flow, a);
            case "discipline_target" -> onDisciplineTarget(state, prompt, flow, a);
            case "health_choose" -> onHealthChoose(state, prompt, flow, a);
            case "lady_choose" -> onLadyChoose(state, prompt, flow, a, random);
            case "lady_return" -> onLadyReturn(state, prompt, flow, a);
            case "homeward_swap" -> onHomewardSwap(state, prompt, flow, a);
            case "news_pass" -> onNewsPass(state, prompt, flow, a);
            case "infected_take" -> onInfectedTake(state, prompt, a);
            default -> throw new BusinessException("未知的私密选择类型");
        }
    }

    private void onCommitteeChoose(GameState state, Prompt prompt, FlowState flow, Map<String, Object> a) {
        long targetId = toLong(a.get("targetId"), "请选择交换对象");
        String actorCardId = asString(a.get("cardId"));
        if (!asLongList(prompt.getData().get("targets")).contains(targetId)) {
            throw new BusinessException("请选择一名仍可交换手牌的玩家");
        }
        PlayerState actor = playerById(state, flow.getActorId());
        PlayerState target = playerById(state, targetId);
        if (actor == null || target == null || target.isLocked() || target.getHand().size() < 2) {
            throw new BusinessException("对方已无法交换手牌");
        }
        if (findCard(actor.getHand(), actorCardId) == null) {
            throw new BusinessException("请选择一张你自己的手牌");
        }
        state.getPrompts().remove(prompt);
        flow.setTargetId(targetId);
        flow.setActorCardId(actorCardId);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("actorId", actor.getId());
        data.put("actorName", actor.getName());
        data.put("cards", ids(target.getHand()));
        addPrompt(state, targetId, "committee_target", "班委 · 选择交换的牌",
                "「" + actor.getName() + "」选择了你。请秘密选择 1 张手牌，双方将在都选好后背面交换。", data);
        touch(state);
    }

    private void onAccompliceChoose(GameState state, Prompt prompt, FlowState flow, Map<String, Object> a) {
        long sourceId = toLong(a.get("sourceId"), "请选择一名拥有疑惑牌的玩家");
        int cardIndex = (int) toLong(a.get("cardIndex"), "请选择要转移的疑惑牌");
        long destId = toLong(a.get("destinationId"), "请选择另一名接收疑惑牌的玩家");
        boolean legalSource = false;
        for (Object raw : asList(prompt.getData().get("sources"))) {
            Map<String, Object> item = asMap(raw);
            if (toLong(item.get("id"), "") == sourceId) {
                legalSource = true;
                break;
            }
        }
        if (!legalSource) {
            throw new BusinessException("请选择一名当前拥有疑惑牌的玩家");
        }
        PlayerState source = playerById(state, sourceId);
        PlayerState dest = playerById(state, destId);
        if (source == null || dest == null) {
            throw new BusinessException("选择的玩家不存在");
        }
        if (sourceId == destId) {
            throw new BusinessException("疑惑牌必须转移给另一名玩家");
        }
        if (cardIndex < 0 || cardIndex >= source.getSuspicion().size()) {
            throw new BusinessException("请选择该玩家面前一张有效的疑惑牌");
        }
        state.getPrompts().remove(prompt);
        CardInstance moved = source.getSuspicion().remove(cardIndex);
        dest.getSuspicion().add(moved);
        note(state, flowActor(state, flow), "共犯者：你将「" + source.getName() + "」面前第 " + (cardIndex + 1)
                + " 张疑惑牌转移给了「" + dest.getName() + "」。");
        log(state, "skill", "「" + (flowActor(state, flow) == null ? "某人" : flowActor(state, flow).getName())
                + "」将「" + source.getName() + "」面前的 1 张疑惑牌转移给了「" + dest.getName() + "」。");
        finishFlowAndAction(state);
    }

    private PlayerState flowActor(GameState state, FlowState flow) {
        return flow == null ? null : playerById(state, flow.getActorId());
    }

    private void onCommitteeTarget(GameState state, Prompt prompt, FlowState flow, Map<String, Object> a) {
        String targetCardId = asString(a.get("cardId"));
        PlayerState actor = playerById(state, flow.getActorId());
        PlayerState target = playerById(state, flow.getTargetId() == null ? 0L : flow.getTargetId());
        if (actor == null || target == null) {
            throw new BusinessException("交换双方已不在牌局中");
        }
        CardInstance actorCard = findCard(actor.getHand(), flow.getActorCardId());
        CardInstance targetCard = findCard(target.getHand(), targetCardId);
        if (actorCard == null || targetCard == null) {
            throw new BusinessException("所选的手牌已经发生变化，请重新选择");
        }
        state.getPrompts().remove(prompt);
        actor.getHand().remove(actorCard);
        target.getHand().remove(targetCard);
        actor.getHand().add(targetCard);
        target.getHand().add(actorCard);
        note(state, actor, "班委交换：你将【" + typeOf(actorCard).displayName() + "】交给「" + target.getName()
                + "」，收到【" + typeOf(targetCard).displayName() + "】。");
        note(state, target, "班委交换：你将【" + typeOf(targetCard).displayName() + "】交给「" + actor.getName()
                + "」，收到【" + typeOf(actorCard).displayName() + "】。");
        log(state, "skill", "「" + actor.getName() + "」与「" + target.getName() + "」秘密交换了 1 张手牌。");
        finishFlowAndAction(state);
    }

    private void onScholarSignal(GameState state, Prompt prompt, FlowState flow, Map<String, Object> a) {
        boolean mandatory = toBool(prompt.getData().get("mandatory"));
        boolean signal = toBool(a.get("signal"));
        if (mandatory && !signal) {
            throw new BusinessException("持有【犯人】时必须伸舌示意");
        }
        state.getPrompts().remove(prompt);
        flow.getPicked().put(prompt.getPlayerId(), signal ? "signal" : "silent");
        PlayerState responder = playerById(state, prompt.getPlayerId());
        if (signal && responder != null) {
            if (mandatory) {
                note(state, responder, "你向「秀才」伸舌示意。");
            } else {
                note(state, responder, "你以【外星人】的身份向「秀才」伸舌示意。");
            }
        }
        if (flow.getPicked().size() < new LinkedHashSet<>(flow.getExpected()).size()) {
            touch(state);
            return;
        }
        PlayerState scholar = playerById(state, flow.getActorId());
        List<String> names = new ArrayList<>();
        for (Long id : new ArrayList<>(flow.getPicked().keySet())) {
            if ("signal".equals(flow.getPicked().get(id))) {
                PlayerState p = playerById(state, id);
                if (p != null) {
                    names.add(p.getName());
                }
            }
        }
        names.sort(Comparator.comparingInt(name -> {
            PlayerState p = state.getPlayers().stream().filter(x -> x.getName().equals(name)).findFirst().orElse(null);
            return p == null ? 99 : p.getSeat();
        }));
        if (scholar != null) {
            if (names.isEmpty()) {
                note(state, scholar, "你睁开眼：没有任何人向你伸舌示意。");
            } else {
                note(state, scholar, "你睁开眼，看到 " + String.join("、", names)
                        + " 向你伸舌示意。你只能确认他们做出了示意，无法分辨是否有人伪装。");
            }
        }
        log(state, "skill", "「秀才」的示意结束，所有人重新睁眼。");
        finishFlowAndAction(state);
    }

    private void onDisciplineTarget(GameState state, Prompt prompt, FlowState flow, Map<String, Object> a) {
        long targetId = toLong(a.get("targetId"), "请选择要查看的玩家");
        if (!asLongList(prompt.getData().get("targets")).contains(targetId)) {
            throw new BusinessException("请选择一名当前可以查看手牌的玩家");
        }
        PlayerState actor = playerById(state, flow.getActorId());
        PlayerState target = playerById(state, targetId);
        if (actor == null || target == null || target.isLocked() || target.getHand().isEmpty()) {
            throw new BusinessException("对方已无法被查看手牌");
        }
        state.getPrompts().remove(prompt);
        String cards = target.getHand().stream()
                .map(c -> "【" + typeOf(c).displayName() + "】")
                .collect(Collectors.joining("、"));
        note(state, actor, "你查看了「" + target.getName() + "」的全部手牌：" + cards + "。");
        log(state, "skill", "「" + actor.getName() + "」查看了「" + target.getName() + "」的全部手牌。");
        finishFlowAndAction(state);
    }

    private void onHealthChoose(GameState state, Prompt prompt, FlowState flow, Map<String, Object> a) {
        long targetId = toLong(a.get("targetId"), "请选择一名拥有正面牌的玩家");
        String cardId = asString(a.get("cardId"));
        PlayerState actor = playerById(state, flow.getActorId());
        PlayerState target = playerById(state, targetId);
        if (actor == null || target == null) {
            throw new BusinessException("目标玩家不存在");
        }
        boolean legalTarget = false;
        for (Object raw : asList(prompt.getData().get("targets"))) {
            Map<String, Object> item = asMap(raw);
            if (toLong(item.get("id"), "") == targetId) {
                legalTarget = true;
                break;
            }
        }
        if (!legalTarget) {
            throw new BusinessException("这名玩家当前没有可取的正面牌");
        }
        CardInstance picked = findCard(target.getPlayed(), cardId);
        if (picked == null) {
            throw new BusinessException("请选择该玩家面前的一张正面牌");
        }
        state.getPrompts().remove(prompt);
        target.getPlayed().remove(picked);
        actor.getHand().add(picked);
        note(state, actor, "保健委员：你从「" + target.getName() + "」面前取走了【" + typeOf(picked).displayName() + "】。");
        log(state, "skill", "「" + actor.getName() + "」从「" + target.getName() + "」面前取走了【"
                + typeOf(picked).displayName() + "】。");
        finishFlowAndAction(state);
    }

    private void onLadyChoose(GameState state, Prompt prompt, FlowState flow, Map<String, Object> a, Random random) {
        long targetId = toLong(a.get("targetId"), "请选择抽取对象");
        if (!asLongList(prompt.getData().get("targets")).contains(targetId)) {
            throw new BusinessException("请选择一名当前可以抽取手牌的玩家");
        }
        PlayerState actor = playerById(state, flow.getActorId());
        PlayerState target = playerById(state, targetId);
        if (actor == null || target == null || target.isLocked() || target.getHand().size() < 2) {
            throw new BusinessException("对方已无法被抽取手牌");
        }
        state.getPrompts().remove(prompt);
        CardInstance drawn = target.getHand().remove(random.nextInt(target.getHand().size()));
        actor.getHand().add(drawn);
        flow.setTargetId(targetId);
        flow.setActorCardId(drawn.getId());
        flow.setKind("LADY_RETURN");
        log(state, "skill", "「" + actor.getName() + "」从「" + target.getName() + "」手中随机抽取了 1 张手牌。");
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("targetId", targetId);
        data.put("targetName", target.getName());
        data.put("drawnId", drawn.getId());
        data.put("cards", ids(actor.getHand()));
        addPrompt(state, actor.getId(), "lady_return", "大小姐 · 选择交还的牌",
                "你抽到了【" + typeOf(drawn).displayName() + "】。请从自己的手牌中选 1 张，背面交给「"
                        + target.getName() + "」。", data);
        touch(state);
    }

    private void onLadyReturn(GameState state, Prompt prompt, FlowState flow, Map<String, Object> a) {
        String cardId = asString(a.get("cardId"));
        PlayerState actor = playerById(state, flow.getActorId());
        PlayerState target = playerById(state, flow.getTargetId() == null ? 0L : flow.getTargetId());
        if (actor == null || target == null) {
            throw new BusinessException("目标玩家不存在");
        }
        CardInstance returned = findCard(actor.getHand(), cardId);
        if (returned == null) {
            throw new BusinessException("请选择一张自己的手牌交还");
        }
        state.getPrompts().remove(prompt);
        actor.getHand().remove(returned);
        target.getHand().add(returned);
        CardInstance drawn = findCard(actor.getHand(), flow.getActorCardId());
        note(state, actor, "大小姐：你从「" + target.getName() + "」抽到【"
                + (drawn == null ? "未知" : typeOf(drawn).displayName()) + "】，并将【" + typeOf(returned).displayName()
                + "】背面交给对方。");
        note(state, target, "大小姐从你的手中随机抽走了 1 张手牌，并交给你【" + typeOf(returned).displayName() + "】。");
        log(state, "skill", "「" + actor.getName() + "」将 1 张手牌背面交给「" + target.getName() + "」。");
        finishFlowAndAction(state);
    }

    private void onHomewardSwap(GameState state, Prompt prompt, FlowState flow, Map<String, Object> a) {
        int zoneIndex = (int) toLong(a.get("zoneIndex"), "请选择遗体处理区的一张牌");
        String cardId = asString(a.get("cardId"));
        PlayerState actor = playerById(state, flow.getActorId());
        if (actor == null) {
            throw new BusinessException("玩家不存在");
        }
        if (zoneIndex < 0 || zoneIndex >= state.getHarmony().size()) {
            throw new BusinessException("请选择遗体处理区中一张有效的牌");
        }
        CardInstance handCard = findCard(actor.getHand(), cardId);
        if (handCard == null) {
            throw new BusinessException("请选择一张自己的手牌用于交换");
        }
        state.getPrompts().remove(prompt);
        actor.getHand().remove(handCard);
        HarmonyCard old = state.getHarmony().remove(zoneIndex);
        actor.getHand().add(old.getCard());
        HarmonyCard replacement = new HarmonyCard();
        replacement.setCard(handCard);
        replacement.setOwnerId(actor.getId());
        replacement.setOwnerName(actor.getName());
        replacement.setOwnerSeat(actor.getSeat());
        state.getHarmony().add(zoneIndex, replacement);
        note(state, actor, "归家部：你用【" + typeOf(handCard).displayName() + "】换回了遗体处理区第 "
                + (zoneIndex + 1) + " 张牌【" + typeOf(old.getCard()).displayName() + "】。");
        log(state, "skill", "「" + actor.getName() + "」将遗体处理区第 " + (zoneIndex + 1)
                + " 张牌与自己的一张手牌交换了。");
        finishFlowAndAction(state);
    }

    private void onNewsPass(GameState state, Prompt prompt, FlowState flow, Map<String, Object> a) {
        String cardId = asString(a.get("cardId"));
        PlayerState sender = playerById(state, prompt.getPlayerId());
        if (sender == null || findCard(sender.getHand(), cardId) == null) {
            throw new BusinessException("请选择一张自己的手牌传出");
        }
        state.getPrompts().remove(prompt);
        flow.getPicked().put(sender.getId(), cardId);
        if (flow.getPicked().size() < new LinkedHashSet<>(flow.getExpected()).size()) {
            touch(state);
            return;
        }
        List<PlayerState> eligible = new ArrayList<>();
        for (Long id : flow.getExpected()) {
            PlayerState p = playerById(state, id);
            if (p != null) {
                eligible.add(p);
            }
        }
        Map<Long, CardInstance> outgoing = new LinkedHashMap<>();
        for (PlayerState p : eligible) {
            CardInstance chosen = findCard(p.getHand(), flow.getPicked().get(p.getId()));
            if (chosen == null) {
                throw new BusinessException("传牌选择已失效");
            }
            outgoing.put(p.getId(), chosen);
        }
        for (PlayerState p : eligible) {
            p.getHand().remove(outgoing.get(p.getId()));
        }
        for (int i = 0; i < eligible.size(); i++) {
            PlayerState from = eligible.get(i);
            PlayerState to = eligible.get((i + 1) % eligible.size());
            CardInstance received = outgoing.get(from.getId());
            to.getHand().add(received);
            note(state, from, "新闻部传牌：你将【" + typeOf(outgoing.get(from.getId())).displayName() + "】传给「"
                    + to.getName() + "」。");
            note(state, to, "新闻部传牌：你从「" + from.getName() + "」收到【" + typeOf(received).displayName() + "】。");
        }
        log(state, "skill", "新闻部传牌完成：" + eligible.size() + " 名玩家各将 1 张手牌秘密传给左手边的玩家。");
        finishFlowAndAction(state);
    }

    private void onInfectedTake(GameState state, Prompt prompt, Map<String, Object> a) {
        int zoneIndex = (int) toLong(a.get("zoneIndex"), "请选择一张遗体处理区的牌");
        PlayerState actor = playerById(state, prompt.getPlayerId());
        if (actor == null) {
            throw new BusinessException("玩家不存在");
        }
        if (zoneIndex < 0 || zoneIndex >= state.getHarmony().size()) {
            throw new BusinessException("请选择遗体处理区中一张有效的牌");
        }
        state.getPrompts().remove(prompt);
        HarmonyCard taken = state.getHarmony().remove(zoneIndex);
        actor.getHand().add(taken.getCard());
        note(state, actor, "感染者效果：你从遗体处理区取回了第 " + (zoneIndex + 1) + " 张牌【"
                + typeOf(taken.getCard()).displayName() + "】。");
        log(state, "skill", "「" + actor.getName() + "」触发【感染者】，从遗体处理区取回 1 张牌加入手牌。");
        state.setFlow(null);
        touch(state);
    }

    // ==================== 回合推进 / 结算 ====================

    private void finishFlowAndAction(GameState state) {
        state.setFlow(null);
        finishAction(state);
    }

    private void finishAction(GameState state) {
        state.setFlow(null);
        for (PlayerState p : state.getPlayers()) {
            if (!p.isLocked() && p.getHand().size() == 1) {
                p.setLocked(true);
                log(state, "system", "「" + p.getName() + "」只剩 1 张手牌，它成为最终身份牌并锁定。");
            }
        }
        if (state.getPlayers().stream().allMatch(PlayerState::isLocked)) {
            settle(state);
            return;
        }
        int oldSeat = state.getCurrentSeat();
        int nextSeat = nextUnlockedSeat(state, oldSeat);
        if (nextSeat <= oldSeat) {
            state.setRound(state.getRound() + 1);
        }
        state.setCurrentSeat(nextSeat);
        PlayerState current = currentPlayer(state);
        logTurnHeader(state);
        if (current != null && containsType(current.getPlayed(), CardType.INFECTED) && !state.getHarmony().isEmpty()) {
            FlowState flow = new FlowState();
            flow.setKind("INFECTED_TAKE");
            flow.setActorId(current.getId());
            state.setFlow(flow);
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("zone", zoneInfo(state));
            data.put("zoneCount", state.getHarmony().size());
            addPrompt(state, current.getId(), "infected_take", "感染者 · 取回一张牌",
                    "你的回合开始：正面打出的【感染者】仍在场上。请从遗体处理区按牌背选择 1 张牌，加入自己的手牌。", data);
            log(state, "skill", "【感染者】的效果发动，「" + current.getName() + "」正从遗体处理区取回 1 张牌。");
        }
        touch(state);
    }

    private void settle(GameState state) {
        List<PlayerState> players = state.getPlayers();
        Result result = new Result();
        int target = targetFor(state.getSeats());
        result.setTarget(target);

        int total = 0;
        List<RevealedCard> harmonyCards = new ArrayList<>();
        for (HarmonyCard hc : state.getHarmony()) {
            CardType t = typeOf(hc.getCard());
            total += t.mp();
            harmonyCards.add(revealedCard(hc.getCard(), t, hc.getOwnerId(), hc.getOwnerName(), hc.getOwnerSeat()));
        }
        result.setHarmonyCards(harmonyCards);
        result.setHarmonyTotal(total);
        result.setHarmonySuccess(total >= target);

        int max = Integer.MIN_VALUE;
        int min = Integer.MAX_VALUE;
        List<SuspicionResult> suspicion = new ArrayList<>();
        for (PlayerState p : players) {
            // 官方规则：疑惑值合计低于 0 时按 0 处理（例如被塞入负 MP 的外星人）。
            int rawSum = p.getSuspicion().stream().mapToInt(c -> typeOf(c).mp()).sum();
            int sum = Math.max(0, rawSum);
            max = Math.max(max, sum);
            min = Math.min(min, sum);
            SuspicionResult sr = new SuspicionResult();
            sr.setPlayerId(p.getId());
            sr.setName(p.getName());
            sr.setSeat(p.getSeat());
            sr.setTotal(sum);
            for (CardInstance c : p.getSuspicion()) {
                sr.getCards().add(revealedCard(c, typeOf(c), p.getId(), p.getName(), p.getSeat()));
            }
            suspicion.add(sr);
        }
        suspicion.sort(Comparator.comparingInt(SuspicionResult::getSeat));
        boolean allEqual = max == min;
        Set<Long> detained = new HashSet<>();
        if (!allEqual) {
            for (SuspicionResult sr : suspicion) {
                if (sr.getTotal() == max) {
                    sr.setDetained(true);
                    detained.add(sr.getPlayerId());
                }
            }
        }
        result.setSuspicion(suspicion);
        result.setDetainedIds(new ArrayList<>(detained));

        Map<Long, CardType> identities = new LinkedHashMap<>();
        for (PlayerState p : players) {
            if (!p.getHand().isEmpty()) {
                identities.put(p.getId(), typeOf(p.getHand().get(0)));
            }
        }
        List<Long> winners = new ArrayList<>();
        Integer priority = null;
        String explanation = "没有任何角色的胜利条件成立，全员败北。";

        // 优先级 1：被拘禁的外星人
        for (PlayerState p : players) {
            if (identities.get(p.getId()) == CardType.ALIEN && detained.contains(p.getId())) {
                winners.add(p.getId());
            }
        }
        if (!winners.isEmpty()) {
            priority = 1;
            explanation = "优先级 1：被拘禁的外星人苏醒了，取得胜利。";
        }
        // 优先级 2：遗体处理失败时的感染者
        if (priority == null && !result.isHarmonySuccess()) {
            for (PlayerState p : players) {
                if (identities.get(p.getId()) == CardType.INFECTED) {
                    winners.add(p.getId());
                }
            }
            if (!winners.isEmpty()) {
                priority = 2;
                explanation = "优先级 2：遗体处理失败，感染者取得胜利。";
            }
        }
        // 优先级 3：未被拘禁的犯人；犯人获胜时共犯者同胜
        if (priority == null) {
            boolean culpritWins = false;
            for (PlayerState p : players) {
                if (identities.get(p.getId()) == CardType.CULPRIT && !detained.contains(p.getId())) {
                    winners.add(p.getId());
                    culpritWins = true;
                }
            }
            if (culpritWins) {
                for (PlayerState p : players) {
                    if (identities.get(p.getId()) == CardType.ACCOMPLICE) {
                        winners.add(p.getId());
                    }
                }
                priority = 3;
                explanation = "优先级 3：犯人未被拘禁，犯人与共犯者取得胜利。";
            }
        }
        // 优先级 4：遗体处理成功时，全部优先值 4 的身份
        if (priority == null && result.isHarmonySuccess()) {
            for (PlayerState p : players) {
                CardType t = identities.get(p.getId());
                if (t != null && t.isSuccessPriority()) {
                    winners.add(p.getId());
                }
            }
            if (!winners.isEmpty()) {
                priority = 4;
                explanation = "优先级 4：遗体处理成功，优先级 4 的身份取得胜利。";
            }
        }
        // 优先级 5：无人获胜时的归家部
        if (priority == null) {
            for (PlayerState p : players) {
                if (identities.get(p.getId()) == CardType.HOMEWARD) {
                    winners.add(p.getId());
                }
            }
            if (!winners.isEmpty()) {
                priority = 5;
                explanation = "优先级 5：无人满足更高优先级条件，归家部取得胜利。";
            }
        }
        result.setWinnerIds(winners);
        result.setWinningPriority(priority);
        result.setExplanation(explanation);
        result.setDetainedIds(suspicion.stream().filter(SuspicionResult::isDetained)
                .map(SuspicionResult::getPlayerId).collect(Collectors.toCollection(ArrayList::new)));

        for (PlayerState p : players) {
            CardType identity = identities.get(p.getId());
            IdentityReveal ir = new IdentityReveal();
            ir.setPlayerId(p.getId());
            ir.setName(p.getName());
            ir.setSeat(p.getSeat());
            ir.setBot(p.isBot());
            if (identity != null) {
                ir.setType(identity.name());
                ir.setNameCard(identity.displayName());
                ir.setMp(identity.mp());
                ir.setPriority(identity.priority());
                ir.setWinCondition(identity.winCondition());
                ir.setImage(identity.image());
            }
            ir.setDetained(detained.contains(p.getId()));
            ir.setWinner(winners.contains(p.getId()));
            result.getIdentities().add(ir);
        }
        result.setIdentities(result.getIdentities().stream()
                .sorted(Comparator.comparingInt(IdentityReveal::getSeat)).toList());
        state.setResult(result);
        state.setStatus(GameState.FINISHED);
        state.setCurrentSeat(-1);
        state.setPrompts(new ArrayList<>());
        state.setFlow(null);
        log(state, "system", "所有玩家都已锁定最终身份。遗体处理区与疑惑区翻开，本局结束。");
        log(state, "system", explanation);
        touch(state);
    }

    // ==================== Bot 自动行动 ====================

    /**
     * 当前状态下是否还有可以立即推进的 Bot 步骤：一个归属于 Bot 的私密选择，
     * 或轮到一名尚未锁定的 Bot 进行普通行动。
     */
    public boolean hasPendingBotStep(GameState state) {
        if (!GameState.PLAYING.equals(state.getStatus())) {
            return false;
        }
        if (pendingBotPrompt(state) != null) {
            return true;
        }
        if (state.getFlow() != null || !state.getPrompts().isEmpty()) {
            return false;
        }
        PlayerState current = currentPlayer(state);
        return current != null && current.isBot() && !current.isLocked() && !current.getHand().isEmpty();
    }

    /**
     * 只推进一个最小的 Bot 步骤：处理一个 Bot 私密选择，或让当前 Bot 执行一次普通行动。
     * 房间服务用它把原本同步完成的整轮结算拆成多个可广播、可观察的中间状态。
     *
     * @return 这一步是否真的发生了行动
     */
    public boolean driveOneBotStep(GameState state, Random random) {
        if (!GameState.PLAYING.equals(state.getStatus())) {
            return false;
        }
        Prompt botPrompt = pendingBotPrompt(state);
        if (botPrompt != null) {
            long versionBefore = state.getVersion();
            Map<String, Object> answer = botAnswer(state, botPrompt, random);
            submitPrompt(state, botPrompt.getPlayerId(), botPrompt.getId(), answer, random);
            // 即使某个技能分支本身没有推进回合，也要让这一步拥有独立的新版本供前端识别。
            if (state.getVersion() == versionBefore) {
                touch(state);
            }
            return true;
        }
        if (state.getFlow() != null || !state.getPrompts().isEmpty()) {
            return false;
        }
        PlayerState current = currentPlayer(state);
        if (current == null || !current.isBot() || current.isLocked() || current.getHand().isEmpty()) {
            return false;
        }
        long versionBefore = state.getVersion();
        botAct(state, current, random);
        if (state.getVersion() == versionBefore) {
            touch(state);
        }
        return true;
    }

    /**
     * 尽最大可能推进所有 Bot 的私密选择与回合，直到轮到真人、等待真人回应或牌局结束。
     *
     * @return 是否有状态变化
     */
    public boolean driveBots(GameState state, Random random) {
        boolean changed = false;
        int guard = 0;
        while (guard++ < 600 && GameState.PLAYING.equals(state.getStatus())) {
            if (!driveOneBotStep(state, random)) {
                break;
            }
            changed = true;
        }
        if (guard >= 600 && hasPendingBotStep(state)) {
            throw new BusinessException("自动行动步数异常，请重开牌局");
        }
        return changed;
    }

    private Prompt pendingBotPrompt(GameState state) {
        for (Prompt p : state.getPrompts()) {
            PlayerState owner = playerById(state, p.getPlayerId());
            if (owner != null && owner.isBot()) {
                return p;
            }
        }
        return null;
    }

    private void botAct(GameState state, PlayerState bot, Random random) {
        if (bot.getHand().isEmpty()) {
            return;
        }
        double roll = random.nextDouble();
        if (roll < 0.58) {
            List<CardInstance> candidates = bot.getHand().stream()
                    .filter(c -> typeOf(c) != CardType.CULPRIT)
                    .toList();
            if (!candidates.isEmpty()) {
                CardInstance card = candidates.get(random.nextInt(candidates.size()));
                action(state, bot.getId(), card.getId(), "FACE_UP", null, random);
                return;
            }
        }
        CardInstance card = bot.getHand().get(random.nextInt(bot.getHand().size()));
        if (roll < 0.86) {
            action(state, bot.getId(), card.getId(), "HARMONY", null, random);
        } else {
            List<PlayerState> others = otherPlayers(state, bot);
            PlayerState target = others.get(random.nextInt(others.size()));
            action(state, bot.getId(), card.getId(), "SUSPICION", target.getId(), random);
        }
    }

    private Map<String, Object> botAnswer(GameState state, Prompt prompt, Random random) {
        Map<String, Object> answer = new LinkedHashMap<>();
        PlayerState me = playerById(state, prompt.getPlayerId());
        switch (prompt.getKind()) {
            case "accomplice_choose" -> {
                List<Object> sources = asList(prompt.getData().get("sources"));
                Map<String, Object> source = asMap(sources.get(random.nextInt(sources.size())));
                long sourceId = toLong(source.get("id"), "");
                int count = (int) toLong(source.get("count"), "0");
                List<PlayerState> destinations = state.getPlayers().stream()
                        .filter(p -> p.getId() != sourceId).toList();
                answer.put("sourceId", sourceId);
                answer.put("cardIndex", random.nextInt(Math.max(1, count)));
                answer.put("destinationId", destinations.get(random.nextInt(destinations.size())).getId());
            }
            case "committee_choose" -> {
                List<Long> targets = asLongList(prompt.getData().get("targets"));
                answer.put("targetId", targets.get(random.nextInt(targets.size())));
                answer.put("cardId", me.getHand().get(random.nextInt(me.getHand().size())).getId());
            }
            case "committee_target", "lady_return" -> {
                List<String> cards = asStringList(prompt.getData().get("cards"));
                answer.put("cardId", cards.get(random.nextInt(cards.size())));
            }
            case "scholar_signal" -> {
                boolean mandatory = toBool(prompt.getData().get("mandatory"));
                answer.put("signal", mandatory || random.nextDouble() < 0.45);
            }
            case "discipline_target" -> {
                List<Long> targets = asLongList(prompt.getData().get("targets"));
                answer.put("targetId", targets.get(random.nextInt(targets.size())));
            }
            case "health_choose" -> {
                List<Object> targets = asList(prompt.getData().get("targets"));
                Map<String, Object> target = asMap(targets.get(random.nextInt(targets.size())));
                List<Object> cards = asList(target.get("cards"));
                Map<String, Object> card = asMap(cards.get(random.nextInt(cards.size())));
                answer.put("targetId", toLong(target.get("id"), ""));
                answer.put("cardId", asString(card.get("id")));
            }
            case "lady_choose" -> {
                List<Long> targets = asLongList(prompt.getData().get("targets"));
                answer.put("targetId", targets.get(random.nextInt(targets.size())));
            }
            case "homeward_swap" -> {
                answer.put("zoneIndex", random.nextInt(state.getHarmony().size()));
                answer.put("cardId", me.getHand().get(random.nextInt(me.getHand().size())).getId());
            }
            case "news_pass" -> {
                List<String> cards = asStringList(prompt.getData().get("cards"));
                answer.put("cardId", cards.get(random.nextInt(cards.size())));
            }
            case "infected_take" -> answer.put("zoneIndex", random.nextInt(state.getHarmony().size()));
            default -> throw new BusinessException("Bot 无法处理私密选择：" + prompt.getKind());
        }
        return answer;
    }

    // ==================== 小工具 ====================

    public GameState copyForTest(GameState state) {
        return state;
    }

    public PlayerState currentPlayer(GameState state) {
        return playerBySeat(state, state.getCurrentSeat());
    }

    public PlayerState playerById(GameState state, long id) {
        return state.getPlayers().stream().filter(p -> p.getId() == id).findFirst().orElse(null);
    }

    public PlayerState playerBySeat(GameState state, int seat) {
        return state.getPlayers().stream().filter(p -> p.getSeat() == seat).findFirst().orElse(null);
    }

    public CardType typeOf(CardInstance card) {
        return CardType.fromKey(card.getType());
    }

    private List<PlayerState> otherPlayers(GameState state, PlayerState actor) {
        return state.getPlayers().stream()
                .filter(p -> p.getId() != actor.getId())
                .sorted(Comparator.comparingInt(PlayerState::getSeat))
                .toList();
    }

    private CardInstance findCard(List<CardInstance> cards, String cardId) {
        if (cardId == null) {
            return null;
        }
        return cards.stream().filter(c -> c.getId().equals(cardId)).findFirst().orElse(null);
    }

    private boolean containsType(List<CardInstance> cards, CardType type) {
        return cards.stream().anyMatch(c -> type.name().equals(c.getType()));
    }

    private void putIntoHarmony(GameState state, CardInstance card, PlayerState owner) {
        HarmonyCard hc = new HarmonyCard();
        hc.setCard(card);
        hc.setOwnerId(owner.getId());
        hc.setOwnerName(owner.getName());
        hc.setOwnerSeat(owner.getSeat());
        state.getHarmony().add(hc);
    }

    private int nextUnlockedSeat(GameState state, int fromSeat) {
        for (int step = 1; step <= state.getSeats(); step++) {
            int seat = (fromSeat + step) % state.getSeats();
            PlayerState p = playerBySeat(state, seat);
            if (p != null && !p.isLocked()) {
                return seat;
            }
            if (seat == fromSeat && p != null && !p.isLocked()) {
                return seat;
            }
        }
        return 0;
    }

    private int firstEmptySeat(GameState state) {
        Set<Integer> used = state.getPlayers().stream().map(PlayerState::getSeat).collect(Collectors.toSet());
        for (int seat = 0; seat < state.getSeats(); seat++) {
            if (!used.contains(seat)) {
                return seat;
            }
        }
        throw new BusinessException("牌桌已经坐满");
    }

    private String safeName(String raw, String fallback) {
        String name = raw == null ? "" : raw.trim();
        if (name.isEmpty()) {
            name = fallback;
        }
        return name.length() > 20 ? name.substring(0, 20) : name;
    }

    private void requireWaiting(GameState state) {
        if (!GameState.WAITING.equals(state.getStatus())) {
            throw new BusinessException("牌局已经开局，不能在大厅中修改座位");
        }
    }

    private void requirePlaying(GameState state) {
        if (!GameState.PLAYING.equals(state.getStatus())) {
            throw new BusinessException("牌局当前不在进行中");
        }
    }

    private void touch(GameState state) {
        state.setVersion(state.getVersion() + 1);
    }

    private void log(GameState state, String kind, String text) {
        LogEntry entry = new LogEntry();
        state.setSeq(state.getSeq() + 1);
        entry.setSeq(state.getSeq());
        entry.setRound(state.getRound());
        entry.setKind(kind);
        entry.setText(text);
        state.getLogs().add(entry);
    }

    private void logTurnHeader(GameState state) {
        PlayerState current = currentPlayer(state);
        if (current != null) {
            log(state, "turn", "—— 第 " + state.getRound() + " 回合 · 轮到「" + current.getName() + "」——");
        }
    }

    private void note(GameState state, PlayerState player, String text) {
        Note note = new Note();
        state.setSeq(state.getSeq() + 1);
        note.setSeq(state.getSeq());
        note.setRound(state.getRound());
        note.setText(text);
        player.getNotes().add(note);
    }

    private void addPrompt(GameState state, long playerId, String kind, String title, String text,
                           Map<String, Object> data) {
        Prompt prompt = new Prompt();
        state.setSeq(state.getSeq() + 1);
        prompt.setId("p" + state.getSeq());
        prompt.setPlayerId(playerId);
        prompt.setKind(kind);
        prompt.setTitle(title);
        prompt.setText(text);
        prompt.setData(new LinkedHashMap<>(data));
        state.getPrompts().add(prompt);
    }

    private List<String> ids(List<CardInstance> cards) {
        return cards.stream().map(CardInstance::getId).collect(Collectors.toCollection(ArrayList::new));
    }

    public Map<String, Object> cardInfo(CardInstance c) {
        CardType t = typeOf(c);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("type", t.name());
        m.put("name", t.displayName());
        m.put("mp", t.mp());
        m.put("priority", t.priority());
        m.put("skill", t.skill());
        m.put("winCondition", t.winCondition());
        m.put("image", t.image());
        return m;
    }

    private RevealedCard revealedCard(CardInstance card, CardType type, long ownerId, String ownerName, int ownerSeat) {
        RevealedCard r = new RevealedCard();
        r.setId(card.getId());
        r.setType(type.name());
        r.setName(type.displayName());
        r.setMp(type.mp());
        r.setPriority(type.priority());
        r.setSkill(type.skill());
        r.setWinCondition(type.winCondition());
        r.setImage(type.image());
        r.setOwnerId(ownerId);
        r.setOwnerName(ownerName);
        r.setOwnerSeat(ownerSeat);
        return r;
    }

    private List<Map<String, Object>> zoneInfo(GameState state) {
        List<Map<String, Object>> zone = new ArrayList<>();
        for (int i = 0; i < state.getHarmony().size(); i++) {
            HarmonyCard hc = state.getHarmony().get(i);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("index", i);
            m.put("ownerName", hc.getOwnerName());
            m.put("ownerSeat", hc.getOwnerSeat());
            zone.add(m);
        }
        return zone;
    }

    private List<Object> asList(Object raw) {
        if (raw instanceof List<?> list) {
            return new ArrayList<>(list);
        }
        return new ArrayList<>();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> asMap(Object raw) {
        if (raw instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        return Map.of();
    }

    private List<Long> asLongList(Object raw) {
        List<Long> out = new ArrayList<>();
        for (Object item : asList(raw)) {
            if (item instanceof Number n) {
                out.add(n.longValue());
            } else if (item != null) {
                try {
                    out.add(Long.parseLong(item.toString()));
                } catch (NumberFormatException ignored) {
                    // 忽略非法项
                }
            }
        }
        return out;
    }

    private List<String> asStringList(Object raw) {
        List<String> out = new ArrayList<>();
        for (Object item : asList(raw)) {
            if (item != null) {
                out.add(item.toString());
            }
        }
        return out;
    }

    private String asString(Object raw) {
        return raw == null ? null : raw.toString();
    }

    private long toLong(Object raw, String error) {
        if (raw instanceof Number n) {
            return n.longValue();
        }
        if (raw != null) {
            try {
                return Long.parseLong(raw.toString());
            } catch (NumberFormatException ignored) {
                // 落到下面
            }
        }
        if (error != null && !error.isEmpty()) {
            throw new BusinessException(error);
        }
        return 0L;
    }

    private boolean toBool(Object raw) {
        if (raw instanceof Boolean b) {
            return b;
        }
        if (raw instanceof Number n) {
            return n.intValue() != 0;
        }
        return raw != null && Set.of("true", "1", "yes", "signal", "on").contains(raw.toString().toLowerCase(Locale.ROOT));
    }
}
