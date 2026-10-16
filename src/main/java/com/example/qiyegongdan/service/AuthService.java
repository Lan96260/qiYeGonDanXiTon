package com.example.qiyegongdan.service;

import com.example.qiyegongdan.dto.AuthDtos;
import com.example.qiyegongdan.entity.Role;
import com.example.qiyegongdan.entity.User;
import com.example.qiyegongdan.exception.BusinessException;
import com.example.qiyegongdan.repository.RoleRepository;
import com.example.qiyegongdan.repository.UserRepository;
import com.example.qiyegongdan.security.JwtTokenProvider;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final OperationLogService logService;
    private final LoginLogService loginLogService;

    public AuthService(AuthenticationManager authenticationManager,
                       UserRepository userRepository,
                       RoleRepository roleRepository,
                       PasswordEncoder passwordEncoder,
                       JwtTokenProvider tokenProvider,
                       OperationLogService logService,
                       LoginLogService loginLogService) {
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
        this.logService = logService;
        this.loginLogService = loginLogService;
    }

    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest login, HttpServletRequest request) {
        try {
            Authentication auth = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(login.username(), login.password()));
            User user = userRepository.findByUsername(login.username()).orElseThrow();
            user.setLastLoginTime(LocalDateTime.now());
            userRepository.save(user);
            String token = tokenProvider.generateToken(user.getUsername(), user.getId());
            loginLogService.record(user.getUsername(), user.getId(), true, "登录成功", request);
            logService.log(user, "LOGIN", "AUTH", user.getId(), "用户登录", request);
            return new AuthDtos.AuthResponse(token, "Bearer", AuthDtos.UserInfo.from(user));
        } catch (DisabledException e) {
            User u = userRepository.findByUsername(login.username()).orElse(null);
            loginLogService.record(login.username(), u != null ? u.getId() : null, false, "账号已被禁用", request);
            throw new BusinessException(403, "账号已被禁用");
        } catch (AuthenticationException e) {
            User u = userRepository.findByUsername(login.username()).orElse(null);
            loginLogService.record(login.username(), u != null ? u.getId() : null, false, "用户名或密码错误", request);
            throw new BusinessException(401, "用户名或密码错误");
        }
    }

    public AuthDtos.AuthResponse register(AuthDtos.RegisterRequest req, HttpServletRequest request) {
        if (userRepository.existsByUsername(req.username())) {
            throw new BusinessException("用户名已存在");
        }
        if (req.email() != null && userRepository.existsByEmail(req.email())) {
            throw new BusinessException("邮箱已被使用");
        }
        User user = new User();
        user.setUsername(req.username());
        user.setPassword(passwordEncoder.encode(req.password()));
        user.setFullName(req.fullName());
        user.setEmail(req.email());
        user.setPhone(req.phone());
        user.setDepartment(req.department());
        user.setEnabled(true);
        roleRepository.findByCode("USER").ifPresent(r -> user.getRoles().add(r));
        userRepository.save(user);
        String token = tokenProvider.generateToken(user.getUsername(), user.getId());
        loginLogService.record(user.getUsername(), user.getId(), true, "注册并登录", request);
        logService.log(user, "REGISTER", "USER", user.getId(), "新用户注册", request);
        return new AuthDtos.AuthResponse(token, "Bearer", AuthDtos.UserInfo.from(user));
    }
}