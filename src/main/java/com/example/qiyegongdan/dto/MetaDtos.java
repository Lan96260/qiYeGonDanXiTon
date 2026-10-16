package com.example.qiyegongdan.dto;

import jakarta.validation.constraints.NotBlank;

import java.util.List;

/** 用户管理与元数据管理 DTO */
public final class MetaDtos {

    private MetaDtos() {
    }

    public record CreateUserRequest(
            @NotBlank(message = "用户名不能为空") String username,
            @NotBlank(message = "密码不能为空") String password,
            String fullName, String email, String phone, String department,
            List<String> roles, Boolean enabled) {
    }

    public record UpdateUserRequest(
            String fullName, String email, String phone, String department,
            List<String> roles, Boolean enabled) {
    }

    public record ResetPasswordRequest(
            @NotBlank(message = "新密码不能为空") String newPassword) {
    }

    public record ChangePasswordRequest(
            @NotBlank(message = "原密码不能为空") String oldPassword,
            @NotBlank(message = "新密码不能为空") String newPassword) {
    }

    public record TicketTypeRequest(
            @NotBlank(message = "类型名称不能为空") String name,
            String description, Boolean active) {
    }

    public record CustomFieldRequest(
            @NotBlank(message = "字段名称不能为空") String name,
            @NotBlank(message = "字段标识不能为空") String fieldKey,
            String dataType, Boolean required, String options, Boolean active) {
    }

    public record FieldBindRequest(List<Long> fieldIds) {
    }

    public record RoleRequest(
            @NotBlank(message = "角色代码不能为空") String code,
            @NotBlank(message = "角色名称不能为空") String name,
            String description) {
    }
}