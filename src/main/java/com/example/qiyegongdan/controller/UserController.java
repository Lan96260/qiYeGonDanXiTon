package com.example.qiyegongdan.controller;

import com.example.qiyegongdan.common.ApiResponse;
import com.example.qiyegongdan.dto.AuthDtos;
import com.example.qiyegongdan.dto.MetaDtos;
import com.example.qiyegongdan.entity.User;
import com.example.qiyegongdan.security.CurrentUserService;
import com.example.qiyegongdan.service.UserService;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 用户管理面板——用户增删改/筛选/分页，仅管理员可执行管理操作 */
@RestController
@RequestMapping("/api/users")
@PreAuthorize("hasAnyRole('ADMIN','MANAGER','AGENT','SUPPORT')")
public class UserController {

    private final UserService userService;
    private final CurrentUserService currentUserService;

    public UserController(UserService userService, CurrentUserService currentUserService) {
        this.userService = userService;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/list")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Map<String, Object>> list(@RequestParam(required = false) String keyword,
                                                 @RequestParam(required = false) Boolean enabled,
                                                 @RequestParam(required = false) String role,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        Page<User> result = userService.list(keyword, enabled, role,
                PageRequest.of(page, size, Sort.by("id").descending()));
        List<AuthDtos.UserInfo> items = result.getContent().stream().map(AuthDtos.UserInfo::from).toList();
        return ApiResponse.ok(Map.of("items", items, "total", result.getTotalElements(),
                "totalPages", result.getTotalPages()));
    }

    @GetMapping("/agents")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<AuthDtos.UserInfo>> agents() {
        return ApiResponse.ok(userService.listByRole("AGENT").stream()
                .map(AuthDtos.UserInfo::from).toList());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or @currentUserService.getCurrentUserId() == #id")
    public ApiResponse<AuthDtos.UserInfo> get(@PathVariable Long id) {
        return ApiResponse.ok(AuthDtos.UserInfo.from(userService.get(id)));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<AuthDtos.UserInfo> create(@Valid @RequestBody MetaDtos.CreateUserRequest req) {
        return ApiResponse.ok(AuthDtos.UserInfo.from(userService.create(req, currentUserService.getCurrentUser())));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or @currentUserService.getCurrentUserId() == #id")
    public ApiResponse<AuthDtos.UserInfo> update(@PathVariable Long id,
                                                 @RequestBody MetaDtos.UpdateUserRequest req) {
        return ApiResponse.ok(AuthDtos.UserInfo.from(userService.update(id, req, currentUserService.getCurrentUser())));
    }

    @PutMapping("/{id}/password")
    public ApiResponse<Void> changePassword(@PathVariable Long id,
                                            @Valid @RequestBody MetaDtos.ChangePasswordRequest req) {
        User current = currentUserService.getCurrentUser();
        if (!current.getId().equals(id) && !current.hasRole("ADMIN")) {
            return new ApiResponse<>(403, "无权限修改他人密码", null);
        }
        userService.changePassword(current.getId().equals(id) ? current : userService.get(id), req);
        return ApiResponse.ok();
    }

    @PutMapping("/{id}/reset-password")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Void> resetPassword(@PathVariable Long id,
                                           @Valid @RequestBody MetaDtos.ResetPasswordRequest req) {
        userService.resetPassword(id, req.newPassword(), currentUserService.getCurrentUser());
        return ApiResponse.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        userService.delete(id, currentUserService.getCurrentUser());
        return ApiResponse.ok();
    }

    @GetMapping("/roles")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<List<Map<String, Object>>> roles() {
        List<Map<String, Object>> roles = userService.listRoles().stream().map(r ->
                Map.<String, Object>of("id", r.getId(), "code", r.getCode(),
                        "name", r.getName(), "description", r.getDescription() == null ? "" : r.getDescription())
        ).toList();
        return ApiResponse.ok(roles);
    }
}