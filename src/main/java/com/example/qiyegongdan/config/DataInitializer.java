package com.example.qiyegongdan.config;

import com.example.qiyegongdan.entity.*;
import com.example.qiyegongdan.enums.FieldDataType;
import com.example.qiyegongdan.enums.TicketPriority;
import com.example.qiyegongdan.enums.TicketStatus;
import com.example.qiyegongdan.repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

/**
 * 初始化基础数据：角色、内置账号、工单类型、自定义字段。
 */
@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner initData(UserRepository userRepository, RoleRepository roleRepository,
                               TicketTypeRepository typeRepository, CustomFieldRepository fieldRepository,
                               TicketRepository ticketRepository, PasswordEncoder passwordEncoder) {
        return args -> {
            // 角色
            Role admin = roleRepository.findByCode("ADMIN").orElseGet(() -> {
                Role r = new Role();
                r.setCode("ADMIN");
                r.setName("系统管理员");
                r.setDescription("拥有全部权限");
                return roleRepository.save(r);
            });
            Role manager = roleRepository.findByCode("MANAGER").orElseGet(() -> {
                Role r = new Role();
                r.setCode("MANAGER");
                r.setName("主管");
                r.setDescription("可管理工单与用户");
                return roleRepository.save(r);
            });
            Role agent = roleRepository.findByCode("AGENT").orElseGet(() -> {
                Role r = new Role();
                r.setCode("AGENT");
                r.setName("处理专员");
                r.setDescription("负责处理工单");
                return roleRepository.save(r);
            });
            Role userRole = roleRepository.findByCode("USER").orElseGet(() -> {
                Role r = new Role();
                r.setCode("USER");
                r.setName("普通用户");
                r.setDescription("提交工单");
                return roleRepository.save(r);
            });

            // 管理员账号
            if (!userRepository.existsByUsername("admin")) {
                User u = new User();
                u.setUsername("admin");
                u.setPassword(passwordEncoder.encode("admin123"));
                u.setFullName("系统管理员");
                u.setEmail("admin@company.com");
                u.setEnabled(true);
                u.getRoles().addAll(List.of(admin, manager, agent, userRole));
                userRepository.save(u);
            }
            if (!userRepository.existsByUsername("agent1")) {
                User u = new User();
                u.setUsername("agent1");
                u.setPassword(passwordEncoder.encode("agent123"));
                u.setFullName("李处理");
                u.setEmail("agent1@company.com");
                u.setDepartment("支持一部");
                u.setEnabled(true);
                u.getRoles().addAll(List.of(agent, userRole));
                userRepository.save(u);
            }
            if (!userRepository.existsByUsername("agent2")) {
                User u = new User();
                u.setUsername("agent2");
                u.setPassword(passwordEncoder.encode("agent123"));
                u.setFullName("王处理");
                u.setEmail("agent2@company.com");
                u.setDepartment("支持二部");
                u.setEnabled(true);
                u.getRoles().addAll(List.of(agent, userRole));
                userRepository.save(u);
            }
            if (!userRepository.existsByUsername("user1")) {
                User u = new User();
                u.setUsername("user1");
                u.setPassword(passwordEncoder.encode("user123"));
                u.setFullName("张员工");
                u.setEmail("user1@company.com");
                u.setEnabled(true);
                u.getRoles().add(userRole);
                userRepository.save(u);
            }

            // 工单类型
            seedType(typeRepository, "故障报修", "设备/系统故障报修");
            seedType(typeRepository, "服务请求", "通用服务申请");
            seedType(typeRepository, "变更申请", "系统或流程变更");
            seedType(typeRepository, "咨询建议", "业务咨询与建议");

            // 自定义字段
            seedField(fieldRepository, "设备编号", "equipmentNo", FieldDataType.TEXT, false, null);
            seedField(fieldRepository, "影响范围", "impact", FieldDataType.SELECT, false, "单点,部门,影响全公司");
            seedField(fieldRepository, "预算金额", "budget", FieldDataType.NUMBER, false, null);
        };
    }

    private void seedType(TicketTypeRepository repo, String name, String desc) {
        if (!repo.existsByName(name)) {
            TicketType t = new TicketType();
            t.setName(name);
            t.setDescription(desc);
            t.setActive(true);
            repo.save(t);
        }
    }

    private void seedField(CustomFieldRepository repo, String name, String key,
                           FieldDataType type, boolean required, String options) {
        if (!repo.existsByFieldKey(key)) {
            CustomField f = new CustomField();
            f.setName(name);
            f.setFieldKey(key);
            f.setDataType(type);
            f.setRequired(required);
            f.setOptions(options);
            f.setActive(true);
            repo.save(f);
        }
    }
}