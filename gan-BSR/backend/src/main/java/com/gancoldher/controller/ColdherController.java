package com.gancoldher.controller;

import com.gancoldher.common.ApiResult;
import com.gancoldher.dto.RoomDtos.ActionRequest;
import com.gancoldher.dto.RoomDtos.AddBotRequest;
import com.gancoldher.dto.RoomDtos.CreateRoomRequest;
import com.gancoldher.dto.RoomDtos.JoinRoomRequest;
import com.gancoldher.dto.RoomDtos.PromptRequest;
import com.gancoldher.dto.RoomDtos.RemoveBotRequest;
import com.gancoldher.engine.CardType;
import com.gancoldher.engine.ColdherEngine;
import com.gancoldher.service.RoomService;
import com.gansys.auth.SysAuthService;
import com.gansys.user.SysUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 牌局 HTTP API。除 /api/meta 外，所有操作都必须携带有效登录 Cookie。
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ColdherController {

    private final RoomService roomService;
    private final SysAuthService sysAuthService;

    @GetMapping("/meta")
    public ApiResult<Map<String, Object>> meta() {
        Map<String, Object> meta = new LinkedHashMap<>();
        List<Map<String, Object>> cards = new ArrayList<>();
        for (CardType type : CardType.values()) {
            Map<String, Object> card = new LinkedHashMap<>();
            card.put("type", type.name());
            card.put("name", type.displayName());
            card.put("mp", type.mp());
            card.put("priority", type.priority());
            card.put("copies", type.copies());
            card.put("skill", type.skill());
            card.put("winCondition", type.winCondition());
            card.put("image", type.image());
            cards.add(card);
        }
        meta.put("cards", cards);
        Map<String, Integer> targets = new LinkedHashMap<>();
        Map<String, Integer> handSizes = new LinkedHashMap<>();
        Map<String, Integer> deckTotals = new LinkedHashMap<>();
        Map<String, Map<String, Integer>> copiesBySeats = new LinkedHashMap<>();
        for (int seats = ColdherEngine.MIN_SEATS; seats <= ColdherEngine.MAX_SEATS; seats++) {
            targets.put(String.valueOf(seats), ColdherEngine.targetFor(seats));
            handSizes.put(String.valueOf(seats), ColdherEngine.deckSizeFor(seats) / seats);
            deckTotals.put(String.valueOf(seats), ColdherEngine.deckSizeFor(seats));
            Map<String, Integer> copies = new LinkedHashMap<>();
            for (CardType type : CardType.values()) {
                copies.put(type.name(), ColdherEngine.copiesFor(seats, type));
            }
            copiesBySeats.put(String.valueOf(seats), copies);
        }
        meta.put("targets", targets);
        meta.put("handSizes", handSizes);
        meta.put("deckTotals", deckTotals);
        meta.put("copiesBySeats", copiesBySeats);
        meta.put("seats", List.of(3, 4, 5, 6));
        meta.put("targetCard", Map.of("name", "遗体少女", "image", "/cards/遗体少女.png",
                "note", "目标 MP 总和 = 12 - 玩家人数；MP 总和达到目标即防腐成功。"));
        return ApiResult.ok(meta);
    }

    @GetMapping("/me")
    public ApiResult<Map<String, Object>> me(HttpServletRequest http) {
        SysUser user = sysAuthService.currentUser(http);
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", user.getId());
        view.put("username", displayName(user));
        view.put("role", user.getRole());
        return ApiResult.ok(view);
    }

    @PostMapping("/rooms")
    public ApiResult<Map<String, Object>> create(@RequestBody CreateRoomRequest request, HttpServletRequest http) {
        SysUser user = sysAuthService.currentUser(http);
        int seats = request == null || request.getSeats() == null ? 4 : request.getSeats();
        return ApiResult.ok(roomService.createRoom(user.getId(), displayName(user), seats));
    }

    @PostMapping("/rooms/join")
    public ApiResult<Map<String, Object>> join(@RequestBody JoinRoomRequest request, HttpServletRequest http) {
        SysUser user = sysAuthService.currentUser(http);
        return ApiResult.ok(roomService.joinRoom(request == null ? null : request.getCode(),
                user.getId(), displayName(user)));
    }

    @GetMapping("/rooms/{code}")
    public ApiResult<Map<String, Object>> view(@PathVariable String code, HttpServletRequest http) {
        SysUser user = sysAuthService.currentUser(http);
        return ApiResult.ok(roomService.getView(code, user.getId()));
    }

    @PostMapping("/rooms/{code}/bot")
    public ApiResult<Map<String, Object>> addBot(@PathVariable String code, @RequestBody(required = false) AddBotRequest request,
                                                 HttpServletRequest http) {
        SysUser user = sysAuthService.currentUser(http);
        return ApiResult.ok(roomService.addBot(code, user.getId()));
    }

    @DeleteMapping("/rooms/{code}/bots/{botId}")
    public ApiResult<Map<String, Object>> removeBot(@PathVariable String code, @PathVariable long botId,
                                                    HttpServletRequest http) {
        SysUser user = sysAuthService.currentUser(http);
        return ApiResult.ok(roomService.removeBot(code, user.getId(), botId));
    }

    @PostMapping("/rooms/{code}/start")
    public ApiResult<Map<String, Object>> start(@PathVariable String code, HttpServletRequest http) {
        SysUser user = sysAuthService.currentUser(http);
        return ApiResult.ok(roomService.start(code, user.getId()));
    }

    @PostMapping("/rooms/{code}/rematch")
    public ApiResult<Map<String, Object>> rematch(@PathVariable String code, HttpServletRequest http) {
        SysUser user = sysAuthService.currentUser(http);
        return ApiResult.ok(roomService.rematch(code, user.getId()));
    }

    @PostMapping("/rooms/{code}/action")
    public ApiResult<Map<String, Object>> action(@PathVariable String code, @RequestBody ActionRequest request,
                                                 HttpServletRequest http) {
        SysUser user = sysAuthService.currentUser(http);
        return ApiResult.ok(roomService.action(code, user.getId(), request));
    }

    @PostMapping("/rooms/{code}/prompt")
    public ApiResult<Map<String, Object>> prompt(@PathVariable String code, @RequestBody PromptRequest request,
                                                 HttpServletRequest http) {
        SysUser user = sysAuthService.currentUser(http);
        return ApiResult.ok(roomService.answerPrompt(code, user.getId(), request));
    }

    @DeleteMapping("/rooms/{code}/leave")
    public ApiResult<Map<String, Object>> leave(@PathVariable String code, HttpServletRequest http) {
        SysUser user = sysAuthService.currentUser(http);
        roomService.leaveRoom(code, user.getId());
        return ApiResult.ok(Map.of("left", true));
    }

    private String displayName(SysUser user) {
        String name = null;
        try {
            name = sysAuthService.username(user.getId());
        } catch (RuntimeException ignored) {
            // 用户目录短暂不可用时仍允许用 JWT 中的用户名进入牌局。
        }
        if (name == null || name.isBlank()) {
            name = user.getUsername();
        }
        return name == null || name.isBlank() ? "旅人" + (Math.abs(user.getId()) % 1000) : name;
    }
}
