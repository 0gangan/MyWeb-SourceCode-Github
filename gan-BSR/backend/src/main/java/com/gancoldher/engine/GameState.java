package com.gancoldher.engine;

import lombok.Data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 一局桌游的完整服务端状态，也是持久化到 ch_room.state_json 的快照。
 * 该对象包含暗牌信息，只在服务端与持久化层流转；下发给前端前必须经过 RoomService 过滤。
 */
@Data
public class GameState {

    public static final String WAITING = "WAITING";
    public static final String PLAYING = "PLAYING";
    public static final String FINISHED = "FINISHED";

    private int seats;
    private String status = WAITING;
    private long hostId;
    private long version;
    private int round = 0;
    private int currentSeat = -1;
    private int seq = 0;
    private int cardSeq = 0;
    private List<PlayerState> players = new ArrayList<>();
    private List<HarmonyCard> harmony = new ArrayList<>();
    private List<Prompt> prompts = new ArrayList<>();
    private FlowState flow;
    private List<LogEntry> logs = new ArrayList<>();
    private Result result;

    @Data
    public static class PlayerState {
        private long id;
        private String name;
        private int seat;
        private boolean bot;
        private List<CardInstance> hand = new ArrayList<>();
        private List<CardInstance> played = new ArrayList<>();
        private List<CardInstance> suspicion = new ArrayList<>();
        private boolean locked;
        private List<Note> notes = new ArrayList<>();
    }

    @Data
    public static class CardInstance {
        private String id;
        private String type;
    }

    @Data
    public static class HarmonyCard {
        private CardInstance card;
        private long ownerId;
        private String ownerName;
        private int ownerSeat;
    }

    @Data
    public static class Note {
        private int seq;
        private int round;
        private String text;
    }

    @Data
    public static class LogEntry {
        private int seq;
        private int round;
        private String kind;
        private String text;
    }

    @Data
    public static class Prompt {
        private String id;
        private String kind;
        private long playerId;
        private String title;
        private String text;
        private Map<String, Object> data = new LinkedHashMap<>();
    }

    @Data
    public static class FlowState {
        private String kind;
        private long actorId;
        private Long targetId;
        private String actorCardId;
        private List<Long> expected = new ArrayList<>();
        private Map<Long, String> picked = new LinkedHashMap<>();
    }

    @Data
    public static class RevealedCard {
        private String id;
        private String type;
        private String name;
        private int mp;
        private int priority;
        private String skill;
        private String winCondition;
        private String image;
        private long ownerId;
        private String ownerName;
        private int ownerSeat;
    }

    @Data
    public static class SuspicionResult {
        private long playerId;
        private String name;
        private int seat;
        private int total;
        private boolean detained;
        private List<RevealedCard> cards = new ArrayList<>();
    }

    @Data
    public static class IdentityReveal {
        private long playerId;
        private String name;
        private int seat;
        private boolean bot;
        private String type;
        private String nameCard;
        private int mp;
        private int priority;
        private String winCondition;
        private String image;
        private boolean detained;
        private boolean winner;
    }

    @Data
    public static class Result {
        private int target;
        private int harmonyTotal;
        private boolean harmonySuccess;
        private List<RevealedCard> harmonyCards = new ArrayList<>();
        private List<SuspicionResult> suspicion = new ArrayList<>();
        private List<Long> detainedIds = new ArrayList<>();
        private List<Long> winnerIds = new ArrayList<>();
        private Integer winningPriority;
        private String explanation;
        private List<IdentityReveal> identities = new ArrayList<>();
    }
}
