package com.example.qiyegongdan.service;

import com.example.qiyegongdan.entity.LoginLog;
import com.example.qiyegongdan.repository.LoginLogRepository;
import jakarta.persistence.criteria.Predicate;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.net.InetAddress;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 登录日志服务：记录成功/失败登录行为，并支持 按用户/IP/结果/时间 筛选查询。
 * 登录日志为只读数据，不提供修改能力。
 */
@Service
public class LoginLogService {

    private final LoginLogRepository logRepository;

    public LoginLogService(LoginLogRepository logRepository) {
        this.logRepository = logRepository;
    }

    /** 记录一次登录行为（成功或失败） */
    public void record(String username, Long userId, boolean success, String detail, HttpServletRequest request) {
        LoginLog log = new LoginLog();
        log.setUsername(username);
        log.setUserId(userId);
        log.setResult(success ? "SUCCESS" : "FAILURE");
        log.setDetail(detail == null || detail.isBlank() ? (success ? "登录成功" : "登录失败") : detail);
        log.setLoginTime(LocalDateTime.now());
        if (request != null) {
            String ip = resolveIp(request);
            log.setIp(ip);
            log.setDevice(parseDevice(request));
            log.setLocation(resolveLocation(ip));
        }
        logRepository.save(log);
    }

    public Page<LoginLog> query(String keyword, String result, LocalDateTime from, LocalDateTime to, Pageable pageable) {
        Specification<LoginLog> spec = (root, q, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (keyword != null && !keyword.isBlank()) {
                String like = "%" + keyword.trim() + "%";
                ps.add(cb.or(cb.like(root.get("username"), like),
                        cb.like(root.get("ip"), like)));
            }
            if (result != null && !result.isBlank()) {
                ps.add(cb.equal(root.get("result"), result.toUpperCase()));
            }
            if (from != null) ps.add(cb.greaterThanOrEqualTo(root.get("loginTime"), from));
            if (to != null) ps.add(cb.lessThanOrEqualTo(root.get("loginTime"), to));
            return cb.and(ps.toArray(new Predicate[0]));
        };
        return logRepository.findAll(spec, pageable);
    }

    private String resolveIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) return realIp.trim();
        return request.getRemoteAddr();
    }

    /** 根据 User-Agent 解析设备摘要（OS · 浏览器） */
    private String parseDevice(HttpServletRequest request) {
        String ua = request.getHeader("User-Agent");
        if (ua == null || ua.isBlank()) return "未知设备";
        String os;
        if (ua.contains("Windows")) os = "Windows";
        else if (ua.contains("iPhone")) os = "iPhone";
        else if (ua.contains("iPad")) os = "iPad";
        else if (ua.contains("Android")) os = "Android";
        else if (ua.contains("Mac OS")) os = "Mac";
        else if (ua.contains("Linux")) os = "Linux";
        else os = "未知系统";
        String browser;
        if (ua.contains("Edg/")) browser = "Edge";
        else if (ua.contains("Chrome")) browser = "Chrome";
        else if (ua.contains("Firefox")) browser = "Firefox";
        else if (ua.contains("Safari")) browser = "Safari";
        else browser = "其他";
        return os + " · " + browser;
    }

    /** 登录地点：企业内部帮助系统，按 内网/外网 + IP 近似标识（可扩展接入 IP 地理服务） */
    private String resolveLocation(String ip) {
        if (ip == null || ip.isBlank()) return "未知";
        try {
            InetAddress addr = InetAddress.getByName(ip);
            if (addr.isLoopbackAddress()) return "本机(127.0.0.1)";
            if (addr.isSiteLocalAddress()) return "内网访问(" + ip + ")";
            if (addr.isAnyLocalAddress() || addr.isLinkLocalAddress()) return "内网访问(" + ip + ")";
        } catch (Exception ignore) {
            // 解析失败时按外网兜底
        }
        return "外网访问(" + ip + ")";
    }
}