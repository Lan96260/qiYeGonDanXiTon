package com.example.qiyegongdan.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * 操作日志——记录所有关键操作，满足企业级审计/追溯要求
 */
@Entity
@Table(name = "operation_logs", indexes = {
        @Index(name = "idx_logs_user", columnList = "userId"),
        @Index(name = "idx_logs_target", columnList = "targetType"),
        @Index(name = "idx_logs_time", columnList = "createdTime")
})
public class OperationLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 操作用户 id，系统操作可为空 */
    private Long userId;

    @Column(length = 50)
    private String username;

    /** 动作，如 CREATE_TICKET / ASSIGN / UPDATE_STATUS 等 */
    @Column(nullable = false, length = 50)
    private String action;

    /** 目标业务类型：TICKET / USER / ROLE 等 */
    @Column(length = 50)
    private String targetType;

    /** 目标业务 id */
    private Long targetId;

    @Column(length = 1000)
    private String detail;

    @Column(length = 64)
    private String ip;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdTime = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getTargetType() { return targetType; }
    public void setTargetType(String targetType) { this.targetType = targetType; }
    public Long getTargetId() { return targetId; }
    public void setTargetId(Long targetId) { this.targetId = targetId; }
    public String getDetail() { return detail; }
    public void setDetail(String detail) { this.detail = detail; }
    public String getIp() { return ip; }
    public void setIp(String ip) { this.ip = ip; }
    public LocalDateTime getCreatedTime() { return createdTime; }
    public void setCreatedTime(LocalDateTime createdTime) { this.createdTime = createdTime; }
}