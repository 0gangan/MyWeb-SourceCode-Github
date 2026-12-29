package com.gancoldher.engine;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gancoldher.common.BusinessException;
import com.gancoldher.engine.GameState.CardInstance;
import com.gancoldher.engine.GameState.HarmonyCard;
import com.gancoldher.engine.GameState.PlayerState;
import com.gancoldher.engine.GameState.Prompt;
import com.gancoldher.engine.GameState.Result;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ColdherEngineTest {

    private final ColdherEngine engine = new ColdherEngine();
    private final Random random = new Random(42);
    private int nextCard = 1;

    @Test
    void deckMatchesOfficialCompositionForAllSeatCounts() {
        for (int seats = 3; seats <= 6; seats++) {
            GameState state = engine.createLobby(seats, 1L, "房主");
            for (int i = 1; i < seats; i++) {
                engine.addBot(state, "AI" + i);
            }
            engine.start(state, new Random(seats * 17L));
            int perPlayer = ColdherEngine.deckSizeFor(seats) / seats;
            int total = 0;
            Set<String> ids = new HashSet<>();
            Map<CardType, Integer> counts = new HashMap<>();
            for (PlayerState p : state.getPlayers()) {
                assertEquals(perPlayer, p.getHand().size());
                for (CardInstance c : p.getHand()) {
                    total++;
                    assertTrue(ids.add(c.getId()), "卡牌实例 id 必须唯一");
                    counts.merge(engine.typeOf(c), 1, Integer::sum);
                }
            }
            assertEquals(ColdherEngine.deckSizeFor(seats), total);
            if (seats == 3) {
                assertEquals(18, total);
            } else if (seats == 5) {
                assertEquals(25, total);
            } else {
                assertEquals(24, total);
            }
            for (CardType type : CardType.values()) {
                assertEquals(ColdherEngine.copiesFor(seats, type), counts.getOrDefault(type, 0),
                        seats + " 人局 " + type.displayName() + " 数量不符");
            }
            PlayerState current = engine.currentPlayer(state);
            assertTrue(current.getHand().stream().anyMatch(c -> engine.typeOf(c) == CardType.PRESIDENT));
        }
        assertEquals(9, ColdherEngine.targetFor(3));
        assertEquals(8, ColdherEngine.targetFor(4));
        assertEquals(7, ColdherEngine.targetFor(5));
        assertEquals(6, ColdherEngine.targetFor(6));
    }

    @Test
    void allSeatCountsCompleteHundredsOfBotGamesWithConservedCards() {
        int[] outcomes = new int[6];
        for (int seats = 3; seats <= 6; seats++) {
            for (int round = 0; round < 80; round++) {
                GameState state = engine.createLobby(seats, 1L, "A");
                for (int i = 1; i < seats; i++) {
                    engine.addBot(state, "B" + i);
                }
                state.getPlayers().get(0).setBot(true);
                Random r = new Random(seats * 1000L + round);
                engine.start(state, r);
                engine.driveBots(state, r);
                if (!GameState.FINISHED.equals(state.getStatus())) {
                    String detail = "seat=" + seats + " round=" + round + " current=" + state.getCurrentSeat()
                            + " turn=" + state.getRound()
                            + " prompts=" + state.getPrompts().stream().map(p -> p.getKind() + "@" + p.getPlayerId()).toList()
                            + " players=" + state.getPlayers().stream()
                            .map(p -> p.getName() + ":lock=" + p.isLocked() + ",hand=" + p.getHand().size()).toList()
                            + " logs=" + state.getLogs().subList(Math.max(0, state.getLogs().size() - 12), state.getLogs().size())
                            .stream().map(GameState.LogEntry::getText).toList();
                    throw new AssertionError(detail);
                }
                assertNotNull(state.getResult());
                assertEquals(seats * (seats == 6 ? 4 : seats == 5 ? 5 : 6), countAllCards(state));
                for (PlayerState p : state.getPlayers()) {
                    assertTrue(p.isLocked());
                    assertEquals(1, p.getHand().size());
                }
                Result result = state.getResult();
                if (result.getWinningPriority() == null) {
                    assertTrue(result.getWinnerIds().isEmpty());
                    outcomes[0]++;
                } else {
                    assertFalse(result.getWinnerIds().isEmpty());
                    outcomes[result.getWinningPriority()]++;
                }
            }
        }
        // 随机模拟应覆盖所有优先级及全员败北，而不是只走通一条分支。
        for (int i = 0; i < outcomes.length; i++) {
            assertTrue(outcomes[i] > 0, "模拟结果没有覆盖分支 " + i);
        }
    }

    @Test
    void criminalCannotBePlayedActively() {
        GameState state = customPlaying(4);
        state.getPlayers().get(0).getHand().add(card("CULPRIT"));
        state.getPlayers().get(0).getHand().add(card("LIBRARY"));
        String culpritId = state.getPlayers().get(0).getHand().get(0).getId();
        assertThrows(BusinessException.class,
                () -> engine.action(state, 1L, culpritId, "FACE_UP", null, random));
    }

    @Test
    void accompliceMovesOneSuspicionToAnotherPlayer() {
        GameState state = customPlaying(4);
        PlayerState actor = state.getPlayers().get(0);
        PlayerState source = state.getPlayers().get(1);
        PlayerState dest = state.getPlayers().get(2);
        actor.getHand().add(card("ACCOMPLICE"));
        actor.getHand().add(card("LIBRARY"));
        CardInstance suspicionCard = card("PRESIDENT");
        source.getSuspicion().add(suspicionCard);
        engine.action(state, 1L, actor.getHand().get(0).getId(), "FACE_UP", null, random);
        Prompt prompt = state.getPrompts().get(0);
        assertEquals("accomplice_choose", prompt.getKind());
        Map<String, Object> answer = new HashMap<>();
        answer.put("sourceId", source.getId());
        answer.put("cardIndex", 0);
        answer.put("destinationId", dest.getId());
        engine.submitPrompt(state, 1L, prompt.getId(), answer, random);
        assertTrue(source.getSuspicion().isEmpty());
        assertEquals(List.of(suspicionCard), dest.getSuspicion());
        assertEquals(1, state.getCurrentSeat());
    }

    @Test
    void committeeSwapsSimultaneouslyChosenCards() {
        GameState state = customPlaying(4);
        PlayerState actor = state.getPlayers().get(0);
        PlayerState target = state.getPlayers().get(1);
        actor.getHand().addAll(List.of(card("COMMITTEE"), card("LIBRARY"), card("PRESIDENT")));
        CardInstance t1 = card("ALIEN");
        CardInstance t2 = card("LADY");
        target.getHand().addAll(List.of(t1, t2));
        String actorGive = actor.getHand().get(1).getId();
        engine.action(state, 1L, actor.getHand().get(0).getId(), "FACE_UP", null, random);
        Prompt first = state.getPrompts().get(0);
        Map<String, Object> choose = new HashMap<>();
        choose.put("targetId", target.getId());
        choose.put("cardId", actorGive);
        engine.submitPrompt(state, 1L, first.getId(), choose, random);
        Prompt targetPrompt = state.getPrompts().stream().filter(p -> p.getPlayerId() == target.getId()).findFirst().orElseThrow();
        assertEquals("committee_target", targetPrompt.getKind());
        engine.submitPrompt(state, target.getId(), targetPrompt.getId(), Map.of("cardId", t2.getId()), random);
        assertTrue(actor.getHand().stream().anyMatch(c -> c.getId().equals(t2.getId())));
        assertTrue(target.getHand().stream().anyMatch(c -> c.getId().equals(actorGive)));
        assertEquals(1, state.getCurrentSeat());
    }

    @Test
    void scholarSeesMandatoryCulpritAndOptionalAlienBluffAndSurvivesJsonReload() throws Exception {
        GameState state = customPlaying(4);
        PlayerState scholar = state.getPlayers().get(0);
        PlayerState culprit = state.getPlayers().get(1);
        PlayerState alien = state.getPlayers().get(2);
        scholar.getHand().addAll(List.of(card("SCHOLAR"), card("LIBRARY")));
        culprit.getHand().addAll(List.of(card("CULPRIT"), card("LADY")));
        alien.getHand().addAll(List.of(card("ALIEN"), card("NEWS")));
        state.getPlayers().get(3).getHand().add(card("PRESIDENT"));
        engine.action(state, 1L, scholar.getHand().get(0).getId(), "FACE_UP", null, random);
        assertEquals(2, state.getPrompts().size());
        ObjectMapper mapper = new ObjectMapper();
        GameState reloaded = mapper.readValue(mapper.writeValueAsString(state), GameState.class);
        Prompt culpritPrompt = reloaded.getPrompts().stream()
                .filter(p -> p.getPlayerId() == culprit.getId()).findFirst().orElseThrow();
        Prompt alienPrompt = reloaded.getPrompts().stream()
                .filter(p -> p.getPlayerId() == alien.getId()).findFirst().orElseThrow();
        assertThrows(BusinessException.class,
                () -> engine.submitPrompt(reloaded, culprit.getId(), culpritPrompt.getId(), Map.of("signal", false), random));
        engine.submitPrompt(reloaded, culprit.getId(), culpritPrompt.getId(), Map.of("signal", true), random);
        engine.submitPrompt(reloaded, alien.getId(), alienPrompt.getId(), Map.of("signal", true), random);
        String notes = reloaded.getPlayers().get(0).getNotes().stream().map(n -> n.getText()).collect(Collectors.joining());
        assertTrue(notes.contains(culprit.getName()));
        assertTrue(notes.contains(alien.getName()));
        assertEquals(1, reloaded.getCurrentSeat());
        assertTrue(reloaded.getPrompts().isEmpty());
    }

    @Test
    void disciplineAndLibraryGivePrivateNotesWithoutChangingHiddenCards() {
        GameState state = customPlaying(4);
        PlayerState actor = state.getPlayers().get(0);
        PlayerState target = state.getPlayers().get(1);
        actor.getHand().addAll(List.of(card("DISCIPLINE"), card("LIBRARY")));
        target.getHand().addAll(List.of(card("ALIEN"), card("LADY")));
        holdHarmony(state, state.getPlayers().get(2), card("PRESIDENT"));
        holdHarmony(state, state.getPlayers().get(3), card("NEWS"));
        String disciplineId = actor.getHand().get(0).getId();
        engine.action(state, 1L, disciplineId, "FACE_UP", null, random);
        Prompt prompt = state.getPrompts().get(0);
        engine.submitPrompt(state, 1L, prompt.getId(), Map.of("targetId", target.getId()), random);
        String notes = actor.getNotes().stream().map(n -> n.getText()).collect(Collectors.joining());
        assertTrue(notes.contains("外星人"));
        assertTrue(notes.contains("大小姐"));
        // 当前轮到玩家 2；轮到玩家 3 时图书馆技能回合已过，这里直接切换回 1 并只验证效果本身。
        state.setCurrentSeat(0);
        engine.action(state, 1L, actor.getHand().get(0).getId(), "FACE_UP", null, random);
        String allNotes = actor.getNotes().stream().map(n -> n.getText()).collect(Collectors.joining());
        assertTrue(allNotes.contains("学生会长"));
        assertTrue(allNotes.contains("新闻部"));
        assertTrue(allNotes.indexOf("学生会长") < allNotes.indexOf("新闻部"));
        assertEquals(2, state.getHarmony().size());
    }

    @Test
    void healthTakesFaceUpCardAndSkipsHealthPlayers() {
        GameState state = customPlaying(4);
        PlayerState actor = state.getPlayers().get(0);
        PlayerState target = state.getPlayers().get(1);
        PlayerState healthHolder = state.getPlayers().get(2);
        actor.getHand().addAll(List.of(card("HEALTH"), card("LIBRARY")));
        CardInstance president = card("PRESIDENT");
        target.getPlayed().add(president);
        healthHolder.getHand().add(card("HEALTH"));
        holdHarmony(state, healthHolder, card("NEWS"));
        engine.action(state, 1L, actor.getHand().get(0).getId(), "FACE_UP", null, random);
        Prompt prompt = state.getPrompts().get(0);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> targets = (List<Map<String, Object>>) prompt.getData().get("targets");
        assertEquals(1, targets.size());
        assertEquals(target.getId(), ((Number) targets.get(0).get("id")).longValue());
        Map<String, Object> answer = new HashMap<>();
        answer.put("targetId", target.getId());
        answer.put("cardId", president.getId());
        engine.submitPrompt(state, 1L, prompt.getId(), answer, random);
        assertTrue(target.getPlayed().isEmpty());
        assertTrue(actor.getHand().stream().anyMatch(c -> c.getId().equals(president.getId())));
    }

    @Test
    void ladyDrawsThenReturnsOneAndLocksAtTurnEnd() {
        GameState state = customPlaying(4);
        PlayerState actor = state.getPlayers().get(0);
        PlayerState target = state.getPlayers().get(1);
        actor.getHand().addAll(List.of(card("LADY"), card("LIBRARY")));
        CardInstance t1 = card("ALIEN");
        CardInstance t2 = card("PRESIDENT");
        target.getHand().addAll(List.of(t1, t2));
        engine.action(state, 1L, actor.getHand().get(0).getId(), "FACE_UP", null, random);
        Prompt choose = state.getPrompts().get(0);
        engine.submitPrompt(state, 1L, choose.getId(), Map.of("targetId", target.getId()), random);
        Prompt giveBack = state.getPrompts().get(0);
        assertEquals("lady_return", giveBack.getKind());
        assertEquals(2, actor.getHand().size());
        assertEquals(1, target.getHand().size());
        String returnedId = (String) giveBack.getData().get("drawnId");
        engine.submitPrompt(state, 1L, giveBack.getId(), Map.of("cardId", returnedId), random);
        assertEquals(1, actor.getHand().size());
        assertTrue(actor.isLocked());
        assertEquals(2, target.getHand().size());
        assertEquals(1, state.getCurrentSeat());
    }

    @Test
    void newsSkipsLockedPlayersAndPassesSimultaneously() {
        GameState state = customPlaying(4);
        PlayerState p0 = state.getPlayers().get(0);
        PlayerState p1 = state.getPlayers().get(1);
        PlayerState p2 = state.getPlayers().get(2);
        PlayerState p3 = state.getPlayers().get(3);
        CardInstance n = card("NEWS");
        CardInstance a = card("LIBRARY");
        CardInstance b = card("PRESIDENT");
        CardInstance c = card("LADY");
        CardInstance d = card("ALIEN");
        CardInstance e = card("INFECTED");
        CardInstance f = card("HEALTH");
        CardInstance g = card("SCHOLAR");
        p0.getHand().addAll(List.of(n, a, b));
        p1.getHand().addAll(List.of(c, d));
        p2.getHand().add(e);
        p2.setLocked(true);
        p3.getHand().addAll(List.of(f, g));
        engine.action(state, 1L, n.getId(), "FACE_UP", null, random);
        List<Prompt> prompts = state.getPrompts();
        assertEquals(Set.of(p0.getId(), p1.getId(), p3.getId()),
                prompts.stream().map(Prompt::getPlayerId).collect(Collectors.toSet()));
        engine.submitPrompt(state, p0.getId(), promptOf(prompts, p0.getId()).getId(), Map.of("cardId", a.getId()), random);
        engine.submitPrompt(state, p1.getId(), promptOf(prompts, p1.getId()).getId(), Map.of("cardId", c.getId()), random);
        engine.submitPrompt(state, p3.getId(), promptOf(prompts, p3.getId()).getId(), Map.of("cardId", f.getId()), random);
        assertTrue(idsOf(p0.getHand()).containsAll(List.of(b.getId(), f.getId())));
        assertTrue(idsOf(p1.getHand()).containsAll(List.of(d.getId(), a.getId())));
        assertTrue(idsOf(p3.getHand()).containsAll(List.of(g.getId(), c.getId())));
        assertEquals(List.of(e.getId()), idsOf(p2.getHand()));
        assertEquals(1, state.getCurrentSeat());
    }

    @Test
    void homewardSwapsOneHandCardWithEmbarkingCardKeepingPosition() {
        GameState state = customPlaying(4);
        PlayerState actor = state.getPlayers().get(0);
        CardInstance home = card("HOMEWARD");
        CardInstance spare = card("LIBRARY");
        CardInstance president = card("PRESIDENT");
        CardInstance alien = card("ALIEN");
        actor.getHand().addAll(List.of(home, spare));
        holdHarmony(state, state.getPlayers().get(1), president);
        holdHarmony(state, state.getPlayers().get(2), alien);
        engine.action(state, 1L, home.getId(), "FACE_UP", null, random);
        Prompt prompt = state.getPrompts().get(0);
        Map<String, Object> answer = new HashMap<>();
        answer.put("zoneIndex", 1);
        answer.put("cardId", spare.getId());
        engine.submitPrompt(state, 1L, prompt.getId(), answer, random);
        assertEquals(List.of(president.getId(), spare.getId()),
                state.getHarmony().stream().map(h -> h.getCard().getId()).toList());
        assertEquals(alien.getId(), actor.getHand().get(0).getId());
        assertTrue(actor.isLocked());
        assertEquals(1, state.getCurrentSeat());
    }

    @Test
    void infectedRecoversAtOwnNextTurnWithoutEndingTurn() {
        GameState state = customPlaying(4);
        PlayerState infected = state.getPlayers().get(0);
        PlayerState p1 = state.getPlayers().get(1);
        CardInstance infectedCard = card("INFECTED");
        infected.getPlayed().add(infectedCard);
        infected.getHand().addAll(List.of(card("LIBRARY"), card("NEWS")));
        CardInstance president = card("PRESIDENT");
        holdHarmony(state, state.getPlayers().get(2), president);
        state.getPlayers().get(2).getHand().add(card("ALIEN"));
        state.getPlayers().get(2).setLocked(true);
        state.getPlayers().get(3).getHand().add(card("LADY"));
        state.getPlayers().get(3).setLocked(true);
        p1.getHand().addAll(List.of(card("PRESIDENT"), card("HEALTH")));
        state.setCurrentSeat(1);
        engine.action(state, p1.getId(), p1.getHand().get(0).getId(), "FACE_UP", null, random);
        assertTrue(p1.isLocked());
        assertEquals(0, state.getCurrentSeat());
        Prompt prompt = state.getPrompts().get(0);
        assertEquals("infected_take", prompt.getKind());
        assertEquals(0, state.getCurrentSeat());
        engine.submitPrompt(state, infected.getId(), prompt.getId(), Map.of("zoneIndex", 0), random);
        assertTrue(idsOf(infected.getHand()).contains(president.getId()));
        assertTrue(state.getHarmony().isEmpty());
        assertEquals(0, state.getCurrentSeat());
        assertTrue(state.getPrompts().isEmpty());
    }

    @Test
    void priorityOneAlienWinsWhenDetainedEvenIfEmbalmingSucceeds() throws Exception {
        Result result = settleSimple(new String[]{"ALIEN", "INFECTED", "HOMEWARD"},
                List.<String[]>of(new String[]{"PRESIDENT", "PRESIDENT", "PRESIDENT"}),
                List.<String[]>of(new String[]{"LIBRARY"}, new String[]{}, new String[]{}), 1);
        assertEquals(1, result.getWinningPriority());
        assertEquals(List.of(1L), result.getWinnerIds());
        assertTrue(result.getDetainedIds().contains(1L));
    }

    @Test
    void priorityTwoInfectedWinsOnFailure() throws Exception {
        Result result = settleSimple(new String[]{"PRESIDENT", "INFECTED", "HOMEWARD"},
                List.<String[]>of(new String[]{"LIBRARY"}), List.of(), 0);
        assertEquals(2, result.getWinningPriority());
        assertEquals(List.of(2L), result.getWinnerIds());
        assertFalse(result.isHarmonySuccess());
    }

    @Test
    void priorityThreeCulpritAndAccompliceWinTogetherWhenCulpritNotDetained() throws Exception {
        Result result = settleSimple(new String[]{"CULPRIT", "ACCOMPLICE", "HOMEWARD"},
                List.<String[]>of(new String[]{"LIBRARY"}), List.of(), 0);
        assertEquals(3, result.getWinningPriority());
        assertEquals(Set.of(1L, 2L), new HashSet<>(result.getWinnerIds()));
    }

    @Test
    void priorityFourSuccessWinsIncludingLadyPerCardArt() throws Exception {
        Result result = settleSimple(new String[]{"PRESIDENT", "LADY", "HOMEWARD"},
                List.<String[]>of(new String[]{"PRESIDENT", "PRESIDENT", "PRESIDENT"}), List.of(), 0);
        assertEquals(4, result.getWinningPriority());
        assertEquals(Set.of(1L, 2L), new HashSet<>(result.getWinnerIds()));
    }

    @Test
    void priorityFiveHomewardWinsWhenNoOneElseDoes() throws Exception {
        Result result = settleSimple(new String[]{"CULPRIT", "HOMEWARD", "PRESIDENT"},
                List.<String[]>of(new String[]{"LIBRARY"}),
                List.<String[]>of(new String[]{"LIBRARY"}, new String[]{}, new String[]{}), 0);
        assertEquals(5, result.getWinningPriority());
        assertEquals(List.of(2L), result.getWinnerIds());
    }

    @Test
    void oneBotStepResolvesExactlyOnePrompt() {
        GameState state = customPlaying(4);
        for (PlayerState player : state.getPlayers()) {
            player.setBot(true);
        }
        PlayerState scholar = state.getPlayers().get(0);
        PlayerState culprit = state.getPlayers().get(1);
        PlayerState alien = state.getPlayers().get(2);
        scholar.getHand().addAll(List.of(card("SCHOLAR"), card("LIBRARY")));
        culprit.getHand().addAll(List.of(card("CULPRIT"), card("LADY")));
        alien.getHand().addAll(List.of(card("ALIEN"), card("NEWS")));
        state.getPlayers().get(3).getHand().add(card("PRESIDENT"));

        engine.action(state, scholar.getId(), scholar.getHand().get(0).getId(), "FACE_UP", null,
                new Random(7));
        assertEquals(2, state.getPrompts().size());
        assertTrue(engine.hasPendingBotStep(state));

        assertTrue(engine.driveOneBotStep(state, new Random(7)));
        assertEquals(1, state.getPrompts().size(), "一次只能处理一名 AI 的私密选择");
        assertTrue(engine.hasPendingBotStep(state));

        assertTrue(engine.driveOneBotStep(state, new Random(7)));
        assertTrue(state.getPrompts().isEmpty());
        assertEquals(1, state.getCurrentSeat());
        assertTrue(engine.hasPendingBotStep(state), "轮到下一名 AI 时只应等待下一步，而不是在同一步内直接出牌");
    }

    @Test
    void steppingThroughAllBotsFinishesAndLeavesHumanTurnsAlone() {
        GameState humanTurn = customPlaying(3);
        humanTurn.getPlayers().get(0).getHand().add(card("LIBRARY"));
        assertFalse(engine.hasPendingBotStep(humanTurn));
        assertFalse(engine.driveOneBotStep(humanTurn, random));

        for (int seats = 3; seats <= 6; seats++) {
            for (int game = 0; game < 20; game++) {
                GameState state = engine.createLobby(seats, 1L, "A");
                for (int i = 1; i < seats; i++) {
                    engine.addBot(state, "B" + i);
                }
                state.getPlayers().get(0).setBot(true);
                Random r = new Random(seats * 1000L + game);
                engine.start(state, r);
                int steps = 0;
                while (engine.hasPendingBotStep(state)) {
                    assertTrue(engine.driveOneBotStep(state, r));
                    assertTrue(++steps < 600, "逐步推进不应超过批量推进的保护上限");
                }
                assertEquals(GameState.FINISHED, state.getStatus());
                assertNotNull(state.getResult());
                assertFalse(engine.hasPendingBotStep(state));
            }
        }
    }

    @Test
    void suspicionNegativeIsClampedToZeroAndAllTiedMeansNoDetention() throws Exception {
        Result result = settleSimple(new String[]{"PRESIDENT", "HOMEWARD", "LADY"},
                List.<String[]>of(new String[]{"LIBRARY"}), List.of(new String[]{"ALIEN"}, new String[]{}, new String[]{}), 0);
        assertTrue(result.getDetainedIds().isEmpty());
        assertEquals(0, result.getSuspicion().stream().filter(s -> s.getSeat() == 0).findFirst().orElseThrow().getTotal());
        // 平票最高者一并拘禁，其他低分玩家不拘禁。
        Result tie = settleSimple(new String[]{"CULPRIT", "ACCOMPLICE", "PRESIDENT"},
                List.<String[]>of(new String[]{"LIBRARY"}),
                List.of(new String[]{"PRESIDENT", "PRESIDENT", "PRESIDENT"}, new String[]{"PRESIDENT", "PRESIDENT", "PRESIDENT"}, new String[]{"LIBRARY"}), 0);
        assertEquals(Set.of(1L, 2L), new HashSet<>(tie.getDetainedIds()));
        assertTrue(tie.getWinnerIds().isEmpty(), "犯人被拘禁，共犯者也不应获胜");
    }

    // ==================== 测试构造辅助 ====================

    private GameState customPlaying(int seats) {
        GameState state = new GameState();
        state.setSeats(seats);
        state.setStatus(GameState.PLAYING);
        state.setHostId(1L);
        state.setRound(1);
        state.setCurrentSeat(0);
        List<PlayerState> players = new ArrayList<>();
        for (int i = 0; i < seats; i++) {
            PlayerState p = new PlayerState();
            p.setId(i + 1L);
            p.setName((char) ('A' + i) + "");
            p.setSeat(i);
            p.setHand(new ArrayList<>());
            p.setPlayed(new ArrayList<>());
            p.setSuspicion(new ArrayList<>());
            p.setNotes(new ArrayList<>());
            players.add(p);
        }
        state.setPlayers(players);
        state.setHarmony(new ArrayList<>());
        state.setPrompts(new ArrayList<>());
        state.setLogs(new ArrayList<>());
        return state;
    }

    private CardInstance card(String type) {
        CardInstance c = new CardInstance();
        c.setId("t" + (nextCard++));
        c.setType(type);
        return c;
    }

    private void holdHarmony(GameState state, PlayerState owner, CardInstance card) {
        HarmonyCard hc = new HarmonyCard();
        hc.setCard(card);
        hc.setOwnerId(owner.getId());
        hc.setOwnerName(owner.getName());
        hc.setOwnerSeat(owner.getSeat());
        state.getHarmony().add(hc);
    }

    private Prompt promptOf(List<Prompt> prompts, long playerId) {
        return prompts.stream().filter(p -> p.getPlayerId() == playerId).findFirst().orElseThrow();
    }

    private List<String> idsOf(List<CardInstance> cards) {
        return cards.stream().map(CardInstance::getId).toList();
    }

    private int countAllCards(GameState state) {
        int total = state.getHarmony().size();
        for (PlayerState p : state.getPlayers()) {
            total += p.getHand().size() + p.getPlayed().size() + p.getSuspicion().size();
        }
        return total;
    }

    /**
     * 直接布置已锁定身份与暗牌后用反射调用私有结算，避免为了验证优先级而依赖随机发牌。
     *
     * @param identityTypes 每名玩家最后一张手牌
     * @param harmonySets   每个数组给中央防腐区各放入一组指定类型的牌（MP 用）
     * @param suspicionSets 每名玩家疑惑区的牌类型，可为 null/空
     * @param currentSeat  仅用于满足调用前提
     */
    private Result settleSimple(String[] identityTypes, List<String[]> harmonySets, List<?> suspicionSets,
                                int currentSeat) throws Exception {
        int seats = identityTypes.length;
        GameState state = customPlaying(seats);
        state.setCurrentSeat(currentSeat);
        for (int i = 0; i < seats; i++) {
            PlayerState p = state.getPlayers().get(i);
            p.getHand().add(card(identityTypes[i]));
            p.setLocked(true);
        }
        for (String[] entry : harmonySets) {
            for (String type : entry) {
                holdHarmony(state, state.getPlayers().get(0), card(type));
            }
        }
        if (suspicionSets != null) {
            for (int i = 0; i < seats && i < suspicionSets.size(); i++) {
                Object entry = suspicionSets.get(i);
                if (entry instanceof String[] arr) {
                    for (String type : arr) {
                        state.getPlayers().get(i).getSuspicion().add(card(type));
                    }
                }
            }
        }
        Method settle = ColdherEngine.class.getDeclaredMethod("settle", GameState.class);
        settle.setAccessible(true);
        settle.invoke(engine, state);
        assertNotNull(state.getResult());
        return state.getResult();
    }
}
