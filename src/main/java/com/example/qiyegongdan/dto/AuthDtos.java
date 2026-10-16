package com.example.qiyegongdan.dto;

import jakarta.validation.constraints.NotBlank;

import java.time.LocalDateTime;
import java.util.List;

/** 认证相关 DTO */
public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank(message = "用户名不能为空") String username,
            @NotBlank(message = "密码不能为空") String password) {
    }

    public record RegisterRequest(
            @NotBlank(message = "用户名不能为空") String username,
            @NotBlank(message = "密码不能为空") String password,
            String fullName, String email, String phone, String department) {
    }

    public record AuthResponse(
            String token,
            String tokenType,
            UserInfo user) {
    }

    public record UserInfo(
            Long id, String username, String fullName, String email,
            String phone, String department, boolean enabled,
            List<String> roles, LocalDateTime createdAt, LocalDateTime lastLoginTime) {
        public static UserInfo from(com.example.qiyegongdan.entity.User u) {
            return new UserInfo(u.getId(), u.getUsername(), u.getFullName(), u.getEmail(),
                    u.getPhone(), u.getDepartment(), u.isEnabled(),
                    u.getRoles().stream().map(com.example.qiyegongdan.entity.Role::getCode).toList(),
                    u.getCreatedAt(), u.getLastLoginTime());
        }
    }
}