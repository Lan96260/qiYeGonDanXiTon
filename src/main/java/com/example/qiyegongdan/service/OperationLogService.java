package com.example.qiyegongdan.service;

import com.example.qiyegongdan.entity.OperationLog;
import com.example.qiyegongdan.entity.User;
import com.example.qiyegongdan.repository.OperationLogRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;

/**
 * 操作日志服务：记录关键业务操作，满足企业级审计要求。
 */
@Service
public class OperationLogService {

    private final OperationLogRepository logRepository;

    public OperationLogService(OperationLogRepository logRepository) {
        this.logRepository = logRepository;
    }

    public void log(User user, String action, String targetType, Long targetId,
                    String detail, HttpServletRequest request) {
        OperationLog log = new OperationLog();
        if (user != null) {
            log.setUserId(user.getId());
            log.setUsername(user.getUsername());
        }
        log.setAction(action);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setDetail(detail);
        if (request != null) {
            log.setIp(resolveIp(request));
        }
        logRepository.save(log);
    }

    public void log(User user, String action, String targetType, Long targetId, String detail) {
        log(user, action, targetType, targetId, detail, null);
    }

    public Page<OperationLog> query(Specification<OperationLog> spec, Pageable pageable) {
        return logRepository.findAll(spec, pageable);
    }

    public Specification<OperationLog> spec(Long userId, String username, String action,
                                            String targetType, LocalDateTime from, LocalDateTime to) {
        Specification<OperationLog> spec = (root, q, cb) -> cb.conjunction();
        if (userId != null) spec = spec.and((root, q, cb) -> cb.equal(root.get("userId"), userId));
        if (username != null && !username.isBlank()) {
            spec = spec.and((root, q, cb) -> cb.like(root.get("username"), "%" + username + "%"));
        }
        if (action != null && !action.isBlank()) {
            spec = spec.and((root, q, cb) -> cb.like(root.get("action"), "%" + action + "%"));
        }
        if (targetType != null && !targetType.isBlank()) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("targetType"), targetType));
        }
        if (from != null) spec = spec.and((root, q, cb) -> cb.greaterThanOrEqualTo(root.get("createdTime"), from));
        if (to != null) spec = spec.and((root, q, cb) -> cb.lessThanOrEqualTo(root.get("createdTime"), to));
        return spec;
    }

    private String resolveIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) return realIp;
        return request.getRemoteAddr();
    }
}