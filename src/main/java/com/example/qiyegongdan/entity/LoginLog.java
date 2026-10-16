package com.example.qiyegongdan.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * 登录日志——记录用户成功/失败登录行为，供管理员审计查询（只读，不可修改）
 */
@Entity
@Table(name = "login_logs", indexes = {
        @Index(name = "idx_loginlogs_user", columnList = "username"),
        @Index(name = "idx_loginlogs_time", columnList = "loginTime"),
        @Index(name = "idx_loginlogs_result", columnList = "result")
})
public class LoginLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 登录账号 userId，登录失败且账号不存在时可为空 */
    private Long userId;

    /** 登录账号（尝试登录的用户名） */
    @Column(nullable = false, length = 50)
    private String username;

    @Column(length = 64)
    private String ip;

    /** 设备摘要，如 "Windows · Edge" */
    @Column(length = 120)
    private String device;

    /** 登录地点（内网/外网 + IP 近似标识，可按需接入地理服务更精确） */
    @Column(length = 200)
    private String location;

    /** 登录结果：SUCCESS / FAILURE */
    @Column(nullable = false, length = 20)
    private String result;

    /** 结果说明：如 登录成功 / 用户名或密码错误 / 账号已禁用 */
    @Column(length = 255)
    private String detail;

    @Column(nullable = false, updatable = false)
    private LocalDateTime loginTime = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getIp() { return ip; }
    public void setIp(String ip) { this.ip = ip; }
    public String getDevice() { return device; }
    public void setDevice(String device) { this.device = device; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getResult() { return result; }
    public void setResult(String result) { this.result = result; }
    public String getDetail() { return detail; }
    public void setDetail(String detail) { this.detail = detail; }
    public LocalDateTime getLoginTime() { return loginTime; }
    public void setLoginTime(LocalDateTime loginTime) { this.loginTime = loginTime; }
}