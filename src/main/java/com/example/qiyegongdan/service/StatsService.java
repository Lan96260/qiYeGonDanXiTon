package com.example.qiyegongdan.service;

import com.example.qiyegongdan.entity.Ticket;
import com.example.qiyegongdan.entity.User;
import com.example.qiyegongdan.enums.TicketPriority;
import com.example.qiyegongdan.enums.TicketStatus;
import com.example.qiyegongdan.repository.TicketRepository;
import com.example.qiyegongdan.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

/** 工单统计与数据可视化数据源 */
@Service
public class StatsService {

    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;

    public StatsService(TicketRepository ticketRepository, UserRepository userRepository) {
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
    }

    /** 概览看板：总体统计 */
    public Map<String, Object> overview() {
        Map<String, Object> result = new LinkedHashMap<>();
        long total = ticketRepository.count();

        Map<String, Long> byStatus = new LinkedHashMap<>();
        Map<String, Long> byPriority = new LinkedHashMap<>();
        Map<String, Long> byType = new LinkedHashMap<>();

        ticketRepository.findAll().forEach(t -> {
            byStatus.merge(t.getStatus().name(), 1L, Long::sum);
            byPriority.merge(t.getPriority().name(), 1L, Long::sum);
            byType.merge(t.getType() != null ? t.getType().getName() : "未分类", 1L, Long::sum);
        });

        long open = byStatus.entrySet().stream()
                .filter(e -> e.getKey().equals("NEW") || e.getKey().equals("ASSIGNED")
                        || e.getKey().equals("IN_PROGRESS") || e.getKey().equals("PENDING_CUSTOMER"))
                .mapToLong(Map.Entry::getValue).sum();
        long avgResolveHours = 0;
        long resolvedCount = byStatus.getOrDefault("CLOSED", 0L);
        if (resolvedCount > 0) {
            long totalHours = 0;
            int n = 0;
            for (Ticket t : ticketRepository.findAll()) {
                if (t.getStatus() == TicketStatus.CLOSED && t.getClosedTime() != null) {
                    totalHours += java.time.Duration.between(t.getCreatedTime(), t.getClosedTime()).toHours();
                    n++;
                }
            }
            avgResolveHours = n > 0 ? totalHours / n : 0;
        }

        result.put("totalTickets", total);
        result.put("openTickets", open);
        result.put("resolvedTickets", resolvedCount);
        result.put("avgResolveHours", avgResolveHours);
        result.put("byStatus", byStatus);
        result.put("byPriority", byPriority);
        result.put("byType", byType);
        return result;
    }

    /** 最近 N 天每日新增工单趋势 */
    public Map<String, Object> trend(int days) {
        int range = days <= 0 ? 7 : days;
        Map<LocalDate, Long> counts = new LinkedHashMap<>();
        LocalDate today = LocalDate.now();
        for (int i = range - 1; i >= 0; i--) {
            counts.put(today.minusDays(i), 0L);
        }
        LocalDateTime from = today.minusDays(range - 1L).atStartOfDay();
        ticketRepository.findAll().forEach(t -> {
            if (t.getCreatedTime() != null && t.getCreatedTime().isAfter(from)) {
                counts.merge(t.getCreatedTime().toLocalDate(), 1L, Long::sum);
            }
        });
        List<String> labels = counts.keySet().stream()
                .map(d -> d.toString()).collect(Collectors.toList());
        List<Long> values = new ArrayList<>(counts.values());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("days", range);
        result.put("labels", labels);
        result.put("values", values);
        return result;
    }

    /** 处理人负载（未结工单数） */
    public List<Map<String, Object>> agentWorkload() {
        List<User> agents = userRepository.findByRoleCode("AGENT");
        if (agents.isEmpty()) agents = userRepository.findByRoleCode("SUPPORT");
        List<Map<String, Object>> list = new ArrayList<>();
        for (User u : agents) {
            long open = ticketRepository.countByAssigneeIdAndStatus(u.getId(), TicketStatus.IN_PROGRESS)
                    + ticketRepository.countByAssigneeIdAndStatus(u.getId(), TicketStatus.ASSIGNED)
                    + ticketRepository.countByAssigneeIdAndStatus(u.getId(), TicketStatus.PENDING_CUSTOMER);
            long total = ticketRepository.countByAssigneeId(u.getId());
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", u.getFullName() != null ? u.getFullName() : u.getUsername());
            item.put("username", u.getUsername());
            item.put("openTickets", open);
            item.put("totalTickets", total);
            list.add(item);
        }
        list.sort((a, b) -> Long.compare((Long) b.get("openTickets"), (Long) a.get("openTickets")));
        return list;
    }

    /** 当前用户工单统计 */
    public Map<String, Object> mine(User user) {
        Map<String, Object> result = new LinkedHashMap<>();
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (Ticket t : ticketRepository.findAll()) {
            boolean mine = userIdEquals(t.getAssignee(), user.getId()) || userIdEquals(t.getCreator(), user.getId());
            if (mine) byStatus.merge(t.getStatus().name(), 1L, Long::sum);
        }
        result.put("mineByStatus", byStatus);
        result.put("assignedToMe", ticketRepository.countByAssigneeIdAndStatus(user.getId(),
                TicketStatus.IN_PROGRESS) + ticketRepository.countByAssigneeIdAndStatus(user.getId(),
                TicketStatus.ASSIGNED) + ticketRepository.countByAssigneeIdAndStatus(user.getId(),
                TicketStatus.PENDING_CUSTOMER));
        return result;
    }

    private boolean userIdEquals(User u, Long id) {
        return u != null && u.getId().equals(id);
    }
}