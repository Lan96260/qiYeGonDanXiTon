package com.example.qiyegongdan.controller;

import com.example.qiyegongdan.common.ApiResponse;
import com.example.qiyegongdan.entity.OperationLog;
import com.example.qiyegongdan.service.OperationLogService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/logs")
@PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
public class LogController {

    private final OperationLogService logService;

    public LogController(OperationLogService logService) {
        this.logService = logService;
    }

    @GetMapping
    public ApiResponse<Map<String, Object>> list(@RequestParam(required = false) Long userId,
                                                 @RequestParam(required = false) String username,
                                                 @RequestParam(required = false) String action,
                                                 @RequestParam(required = false) String targetType,
                                                 @RequestParam(required = false) String from,
                                                 @RequestParam(required = false) String to,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        var spec = logService.spec(userId, username, action, targetType,
                from != null ? LocalDateTime.parse(from) : null,
                to != null ? LocalDateTime.parse(to) : null);
        Page<OperationLog> result = logService.query(spec, PageRequest.of(page, size, Sort.by("id").descending()));
        return ApiResponse.ok(Map.of("items", result.getContent(), "total", result.getTotalElements(),
                "totalPages", result.getTotalPages()));
    }
}