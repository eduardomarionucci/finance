package com.ifpr.backend.controller;

import com.ifpr.backend.service.LiveUpdates;
import com.ifpr.backend.service.UserService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/v1/events")
public class LiveUpdatesController {
    private final LiveUpdates updates;
    private final UserService users;
    public LiveUpdatesController(LiveUpdates updates, UserService users) { this.updates = updates; this.users = users; }
    @GetMapping(produces = "text/event-stream")
    public SseEmitter connect(HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Accel-Buffering", "no");
        return updates.connect(users.getCurrentUser().getId());
    }
}
