package com.example.qiyegongdan.controller;

import com.example.qiyegongdan.common.ApiResponse;
import com.example.qiyegongdan.dto.AuthDtos;
import com.example.qiyegongdan.entity.User;
import com.example.qiyegongdan.security.CurrentUserService;
import com.example.qiyegongdan.service.AuthService;
import com.example.qiyegongdan.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final CurrentUserService currentUserService;
    private final UserService userService;

    public AuthController(AuthService authService, CurrentUserService currentUserService,
                          UserService userService) {
        this.authService = authService;
        this.currentUserService = currentUserService;
        this.userService = userService;
    }

    @PostMapping("/login")
    public ApiResponse<AuthDtos.AuthResponse> login(@Valid @RequestBody AuthDtos.LoginRequest req,
                                                    HttpServletRequest request) {
        return ApiResponse.ok(authService.login(req, request));
    }

    @PostMapping("/register")
    public ApiResponse<AuthDtos.AuthResponse> register(@Valid @RequestBody AuthDtos.RegisterRequest req,
                                                       HttpServletRequest request) {
        return ApiResponse.ok(authService.register(req, request));
    }

    /** 当前登录用户信息 */
    @GetMapping("/me")
    public ApiResponse<AuthDtos.UserInfo> me() {
        User user = currentUserService.getCurrentUser();
        return ApiResponse.ok(AuthDtos.UserInfo.from(user));
    }
}