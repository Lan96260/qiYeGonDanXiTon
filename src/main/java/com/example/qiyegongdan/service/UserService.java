package com.example.qiyegongdan.service;

import com.example.qiyegongdan.dto.AuthDtos;
import com.example.qiyegongdan.dto.MetaDtos;
import com.example.qiyegongdan.entity.Role;
import com.example.qiyegongdan.entity.User;
import com.example.qiyegongdan.exception.BusinessException;
import com.example.qiyegongdan.repository.RoleRepository;
import com.example.qiyegongdan.repository.UserRepository;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final OperationLogService logService;

    public UserService(UserRepository userRepository, RoleRepository roleRepository,
                       PasswordEncoder passwordEncoder, OperationLogService logService) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.logService = logService;
    }

    public Page<User> list(String keyword, Boolean enabled, String roleCode, Pageable pageable) {
        Specification<User> spec = (root, q, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (keyword != null && !keyword.isBlank()) {
                String like = "%" + keyword.trim() + "%";
                ps.add(cb.or(cb.like(root.get("username"), like),
                        cb.like(root.get("fullName"), like)));
            }
            if (enabled != null) {
                ps.add(cb.equal(root.get("enabled"), enabled));
            }
            if (roleCode != null && !roleCode.isBlank()) {
                Join<Object, Object> roles = root.join("roles");
                ps.add(cb.equal(roles.get("code"), roleCode));
                q.distinct(true);
            }
            return cb.and(ps.toArray(new Predicate[0]));
        };
        return userRepository.findAll(spec, pageable);
    }

    public User get(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new BusinessException(404, "用户不存在"));
    }

    public List<User> listByRole(String roleCode) {
        return userRepository.findByRoleCode(roleCode);
    }

    @Transactional
    public User create(MetaDtos.CreateUserRequest req, User operator) {
        if (userRepository.existsByUsername(req.username())) {
            throw new BusinessException("用户名已存在");
        }
        User user = new User();
        user.setUsername(req.username());
        user.setPassword(passwordEncoder.encode(req.password()));
        user.setFullName(req.fullName());
        user.setEmail(req.email());
        user.setPhone(req.phone());
        user.setDepartment(req.department());
        user.setEnabled(req.enabled() == null || req.enabled());
        if (req.roles() != null) user.setRoles(resolveRoles(req.roles()));
        userRepository.save(user);
        logService.log(operator, "CREATE_USER", "USER", user.getId(), "创建用户: " + user.getUsername());
        return user;
    }

    @Transactional
    public User update(Long id, MetaDtos.UpdateUserRequest req, User operator) {
        User user = get(id);
        if (req.fullName() != null) user.setFullName(req.fullName());
        if (req.email() != null) user.setEmail(req.email());
        if (req.phone() != null) user.setPhone(req.phone());
        if (req.department() != null) user.setDepartment(req.department());
        if (req.roles() != null) user.setRoles(resolveRoles(req.roles()));
        if (req.enabled() != null) {
            if (!req.enabled() && operator != null && operator.getId().equals(id)) {
                throw new BusinessException("不能禁用当前登录账号");
            }
            user.setEnabled(req.enabled());
        }
        userRepository.save(user);
        logService.log(operator, "UPDATE_USER", "USER", user.getId(), "更新用户: " + user.getUsername());
        return user;
    }

    /** 管理员重置密码（无需原密码） */
    @Transactional
    public void resetPassword(Long id, String newPassword, User operator) {
        User user = get(id);
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        logService.log(operator, "RESET_PASSWORD", "USER", user.getId(), "重置密码: " + user.getUsername());
    }

    @Transactional
    public void changePassword(User user, MetaDtos.ChangePasswordRequest req) {
        if (!passwordEncoder.matches(req.oldPassword(), user.getPassword())) {
            throw new BusinessException("原密码不正确");
        }
        user.setPassword(passwordEncoder.encode(req.newPassword()));
        userRepository.save(user);
        logService.log(user, "CHANGE_PASSWORD", "USER", user.getId(), "修改密码");
    }

    @Transactional
    public void delete(Long id, User operator) {
        if (operator != null && operator.getId().equals(id)) {
            throw new BusinessException("不能删除当前登录账号");
        }
        User user = get(id);
        userRepository.delete(user);
        logService.log(operator, "DELETE_USER", "USER", id, "删除用户: " + user.getUsername());
    }

    private Set<Role> resolveRoles(List<String> roleCodes) {
        Set<Role> roles = new HashSet<>();
        if (roleCodes == null) return roles;
        for (String code : roleCodes) {
            Role r = roleRepository.findByCode(code)
                    .orElseThrow(() -> new BusinessException("角色不存在: " + code));
            roles.add(r);
        }
        return roles;
    }

    // ===== 角色管理 =====
    public List<Role> listRoles() {
        return roleRepository.findAll();
    }

    @Transactional
    public Role createRole(MetaDtos.RoleRequest req) {
        if (roleRepository.existsByCode(req.code())) {
            throw new BusinessException("角色代码已存在");
        }
        Role role = new Role();
        role.setCode(req.code());
        role.setName(req.name());
        role.setDescription(req.description());
        roleRepository.save(role);
        return role;
    }

    public AuthDtos.UserInfo toInfo(User u) {
        return AuthDtos.UserInfo.from(u);
    }
}