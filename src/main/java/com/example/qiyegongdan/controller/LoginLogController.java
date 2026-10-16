package com.example.qiyegongdan.controller;

import com.example.qiyegongdan.common.ApiResponse;
import com.example.qiyegongdan.entity.LoginLog;
import com.example.qiyegongdan.service.LoginLogService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 登录日志面板——仅管理员可访问，只读查询 + 导出。
 * 不提供新增/删除/修改登录日志的能力。
 */
@RestController
@RequestMapping("/api/login-logs")
@PreAuthorize("hasRole('ADMIN')")
public class LoginLogController {

    private final LoginLogService logService;

    public LoginLogController(LoginLogService logService) {
        this.logService = logService;
    }

    @GetMapping
    public ApiResponse<Map<String, Object>> list(@RequestParam(required = false) String keyword,
                                                 @RequestParam(required = false) String result,
                                                 @RequestParam(required = false) String from,
                                                 @RequestParam(required = false) String to,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        Page<LoginLog> p = logService.query(keyword, result,
                from != null && !from.isBlank() ? LocalDateTime.parse(from) : null,
                to != null && !to.isBlank() ? LocalDateTime.parse(to) : null,
                PageRequest.of(page, size, Sort.by("id").descending()));
        return ApiResponse.ok(Map.of("items", p.getContent(), "total", p.getTotalElements(),
                "totalPages", p.getTotalPages()));
    }

    /** 导出登录日志（CSV，UTF-8 BOM，Excel 可直接打开）——按当前筛选条件导出 */
    @GetMapping("/export")
    public void export(@RequestParam(required = false) String keyword,
                       @RequestParam(required = false) String result,
                       @RequestParam(required = false) String from,
                       @RequestParam(required = false) String to,
                       HttpServletResponse response) throws IOException {
        List<LoginLog> all = logService.query(keyword, result,
                from != null && !from.isBlank() ? LocalDateTime.parse(from) : null,
                to != null && !to.isBlank() ? LocalDateTime.parse(to) : null,
                PageRequest.of(0, 100000)).getContent();

        String filename = "登录日志_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".csv";
        String encoded = URLEncoder.encode(filename, StandardCharsets.UTF_8).replace("+", "%20");
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + encoded);

        DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        StringBuilder sb = new StringBuilder("\uFEFF"); // BOM 解决 Excel 中文乱码
        sb.append("日志ID,登录用户,登录IP,登录设备,登录时间,登录结果,登录地点\n");
        for (LoginLog l : all) {
            int status = "SUCCESS".equals(l.getResult()) ? 1 : 0;
            sb.append(l.getId()).append(',')
              .append(csv(l.getUsername())).append(',')
              .append(csv(l.getIp())).append(',')
              .append(csv(l.getDevice())).append(',')
              .append(l.getLoginTime() != null ? l.getLoginTime().format(dtf) : "").append(',')
              .append(status).append(',')
              .append(csv(l.getLocation())).append('\n');
        }
        try (OutputStream os = response.getOutputStream()) {
            os.write(sb.toString().getBytes(StandardCharsets.UTF_8));
            os.flush();
        }
    }

    private String csv(String s) {
        if (s == null) return "";
        String v = String.valueOf(s).replace("\"", "\"\"");
        return (v.contains(",") || v.contains("\n")) ? "\"" + v + "\"" : v;
    }
}