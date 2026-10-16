package com.example.qiyegongdan.controller;

import com.example.qiyegongdan.common.ApiResponse;
import com.example.qiyegongdan.entity.User;
import com.example.qiyegongdan.security.CurrentUserService;
import com.example.qiyegongdan.service.StatsService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/stats")
public class StatsController {

    private final StatsService statsService;
    private final CurrentUserService currentUserService;

    public StatsController(StatsService statsService, CurrentUserService currentUserService) {
        this.statsService = statsService;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/overview")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','AGENT','SUPPORT')")
    public ApiResponse<Map<String, Object>> overview() {
        return ApiResponse.ok(statsService.overview());
    }

    @GetMapping("/trend")
    public ApiResponse<Map<String, Object>> trend(@RequestParam(defaultValue = "7") int days) {
        return ApiResponse.ok(statsService.trend(days));
    }

    @GetMapping("/workload")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public ApiResponse<List<Map<String, Object>>> workload() {
        return ApiResponse.ok(statsService.agentWorkload());
    }

    @GetMapping("/mine")
    public ApiResponse<Map<String, Object>> mine() {
        User user = currentUserService.getCurrentUser();
        return ApiResponse.ok(statsService.mine(user));
    }
}