package com.example.qiyegongdan.service;

import com.example.qiyegongdan.dto.TicketDtos;
import com.example.qiyegongdan.entity.*;
import com.example.qiyegongdan.enums.FieldDataType;
import com.example.qiyegongdan.enums.TicketPriority;
import com.example.qiyegongdan.enums.TicketStatus;
import com.example.qiyegongdan.exception.BusinessException;
import com.example.qiyegongdan.repository.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class TicketService {

    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;
    private final TicketTypeRepository typeRepository;
    private final CustomFieldRepository fieldRepository;
    private final CustomFieldValueRepository fieldValueRepository;
    private final TicketCommentRepository commentRepository;
    private final OperationLogService logService;

    public TicketService(TicketRepository ticketRepository, UserRepository userRepository,
                         TicketTypeRepository typeRepository, CustomFieldRepository fieldRepository,
                         CustomFieldValueRepository fieldValueRepository,
                         TicketCommentRepository commentRepository, OperationLogService logService) {
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
        this.typeRepository = typeRepository;
        this.fieldRepository = fieldRepository;
        this.fieldValueRepository = fieldValueRepository;
        this.commentRepository = commentRepository;
        this.logService = logService;
    }

    @Transactional
    public Ticket create(TicketDtos.CreateTicketRequest req, User creator, HttpServletRequest request) {
        Ticket ticket = new Ticket();
        ticket.setTicketNo(generateTicketNo());
        ticket.setTitle(req.title());
        ticket.setDescription(req.description());
        ticket.setPriority(req.priority() != null
                ? TicketPriority.valueOf(req.priority().toUpperCase()) : TicketPriority.MEDIUM);
        ticket.setCreator(creator);
        ticket.setStatus(TicketStatus.NEW);
        if (req.typeId() != null) {
            ticket.setType(typeRepository.findById(req.typeId())
                    .orElseThrow(() -> new BusinessException("工单类型不存在")));
        }
        if (req.dueTime() != null) {
            ticket.setDueTime(parseTime(req.dueTime()));
        }
        // 分配处理人：手动 or 自动
        if (req.assigneeId() != null) {
            User assignee = userRepository.findById(req.assigneeId())
                    .orElseThrow(() -> new BusinessException("处理人不存在"));
            ticket.setAssignee(assignee);
            ticket.setStatus(TicketStatus.ASSIGNED);
        } else {
            User auto = pickAutoAssignee();
            if (auto != null) {
                ticket.setAssignee(auto);
                ticket.setStatus(TicketStatus.ASSIGNED);
            }
        }
        ticketRepository.save(ticket);
        // 保存自定义字段值
        if (req.customValues() != null && !req.customValues().isEmpty()) {
            saveCustomValues(ticket, req.customValues());
        }
        if (req.description() != null && !req.description().isBlank()) {
            addCommentInternal(ticket, creator, "创建工单，补充说明：" + req.description());
        }
        logService.log(creator, "CREATE_TICKET", "TICKET", ticket.getId(),
                "创建工单 " + ticket.getTicketNo() + (ticket.getAssignee() != null
                        ? "，自动/指定分配至 " + ticket.getAssignee().getUsername() : ""), request);
        return ticket;
    }

    // ===== 自动分配策略：选择未结工单最少且启用的 AGENT/SUPPORT 角色用户 =====
    private User pickAutoAssignee() {
        List<User> candidates = userRepository.findByRoleCode("AGENT");
        if (candidates.isEmpty()) {
            candidates = userRepository.findByRoleCode("SUPPORT");
        }
        if (candidates.isEmpty()) return null;
        candidates.removeIf(u -> !u.isEnabled());
        return candidates.stream()
                .min(Comparator.comparingLong(u -> ticketRepository
                        .countByAssigneeIdAndStatus(u.getId(), TicketStatus.NEW)
                        + ticketRepository.countByAssigneeIdAndStatus(u.getId(), TicketStatus.ASSIGNED)
                        + ticketRepository.countByAssigneeIdAndStatus(u.getId(), TicketStatus.IN_PROGRESS)
                        + ticketRepository.countByAssigneeIdAndStatus(u.getId(), TicketStatus.PENDING_CUSTOMER)))
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public Page<Map<String, Object>> list(String keyword, String status, String priority, Long typeId,
                                          Long assigneeId, Long creatorId, Pageable pageable) {
        Page<Ticket> page = ticketRepository.findAll(
                buildSpec(keyword, status, priority, typeId, assigneeId, creatorId), pageable);
        return page.map(this::listItem);
    }

    /**
     * 数据级权限列表查询：ADMIN/MANAGER 可见全部；其余角色仅可见"本人创建或分配给本人"的工单。
     * 通过 AND 融合传入的筛选条件，非管理员即便传入他人 creatorId/assigneeId 也只会得到空集，杜绝越权枚举。
     */
    @Transactional(readOnly = true)
    public Page<Map<String, Object>> listScoped(String keyword, String status, String priority, Long typeId,
                                                Long assigneeId, Long creatorId, User currentUser,
                                                Pageable pageable) {
        Specification<Ticket> spec = buildSpec(keyword, status, priority, typeId, assigneeId, creatorId);
        if (currentUser != null && !currentUser.hasRole("ADMIN") && !currentUser.hasRole("MANAGER")) {
            Long uid = currentUser.getId();
            spec = spec.and((root, q, cb) -> cb.or(
                    cb.equal(root.get("creator").get("id"), uid),
                    cb.equal(root.get("assignee").get("id"), uid)));
        }
        return ticketRepository.findAll(spec, pageable).map(this::listItem);
    }

    /**
     * 校验当前用户能否访问某工单（查看/评论/上传/下载）。ADMIN/MANAGER 始终放行，
     * 其余角色要求为创建人或处理人。
     */
    @Transactional(readOnly = true)
    public void assertCanAccess(Long id, User user, String action) {
        Ticket ticket = get(id);
        boolean privileged = user.hasRole("ADMIN") || user.hasRole("MANAGER");
        boolean isCreator = ticket.getCreator().getId().equals(user.getId());
        boolean isAssignee = ticket.getAssignee() != null
                && ticket.getAssignee().getId().equals(user.getId());
        if (!privileged && !isCreator && !isAssignee) {
            throw new BusinessException(403, "无权" + action + "该工单");
        }
    }

    private Specification<Ticket> buildSpec(String keyword, String status, String priority,
                                            Long typeId, Long assigneeId, Long creatorId) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (keyword != null && !keyword.isBlank()) {
                String like = "%" + keyword + "%";
                predicates.add(cb.or(cb.like(root.get("title"), like),
                        cb.like(root.get("ticketNo"), like),
                        cb.like(root.get("description"), like)));
            }
            if (status != null && !status.isBlank()) {
                predicates.add(cb.equal(root.get("status"), TicketStatus.valueOf(status.toUpperCase())));
            }
            if (priority != null && !priority.isBlank()) {
                predicates.add(cb.equal(root.get("priority"), TicketPriority.valueOf(priority.toUpperCase())));
            }
            if (typeId != null) {
                predicates.add(cb.equal(root.get("type").get("id"), typeId));
            }
            if (assigneeId != null) {
                predicates.add(cb.equal(root.get("assignee").get("id"), assigneeId));
            }
            if (creatorId != null) {
                predicates.add(cb.equal(root.get("creator").get("id"), creatorId));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    public Ticket get(Long id) {
        return ticketRepository.findById(id)
                .orElseThrow(() -> new BusinessException(404, "工单不存在"));
    }

    @Transactional
    public Ticket assign(Long id, Long assigneeId, User operator, HttpServletRequest request) {
        Ticket ticket = get(id);
        User assignee = userRepository.findById(assigneeId)
                .orElseThrow(() -> new BusinessException("处理人不存在"));
        ticket.setAssignee(assignee);
        if (ticket.getStatus() == TicketStatus.NEW || ticket.getStatus() == TicketStatus.REJECTED) {
            ticket.setStatus(TicketStatus.ASSIGNED);
        }
        ticket.setUpdatedTime(LocalDateTime.now());
        ticketRepository.save(ticket);
        addCommentInternal(ticket, operator, "将该工单分配给 " + assignee.getUsername());
        logService.log(operator, "ASSIGN_TICKET", "TICKET", id,
                "工单 " + ticket.getTicketNo() + " 分配给 " + assignee.getUsername(), request);
        return ticket;
    }

    @Transactional
    public Ticket autoAssign(Long id, User operator, HttpServletRequest request) {
        Ticket ticket = get(id);
        if (ticket.getAssignee() != null) {
            throw new BusinessException("工单已有处理人，无需自动分配");
        }
        User auto = pickAutoAssignee();
        if (auto == null) {
            throw new BusinessException("当前没有可用的处理人员");
        }
        ticket.setAssignee(auto);
        if (ticket.getStatus() == TicketStatus.NEW || ticket.getStatus() == TicketStatus.REJECTED) {
            ticket.setStatus(TicketStatus.ASSIGNED);
        }
        ticket.setUpdatedTime(LocalDateTime.now());
        ticketRepository.save(ticket);
        addCommentInternal(ticket, operator, "系统自动分配至 " + auto.getUsername());
        logService.log(operator, "AUTO_ASSIGN_TICKET", "TICKET", id,
                "自动分配至 " + auto.getUsername(), request);
        return ticket;
    }

    @Transactional
    public Ticket transition(Long id, TicketStatus target, String comment, User operator,
                             HttpServletRequest request) {
        Ticket ticket = get(id);
        TicketStatus current = ticket.getStatus();
        if (!current.canTransitionTo(target)) {
            throw new BusinessException("非法状态流转: " + current.getLabel() + " -> " + target.getLabel());
        }
        // 权限约束：非管理员/处理人/创建者不允许推进状态
        if (!operator.hasRole("ADMIN")
                && (ticket.getAssignee() == null || !ticket.getAssignee().getId().equals(operator.getId()))
                && !ticket.getCreator().getId().equals(operator.getId())) {
            throw new BusinessException(403, "无权推进该工单状态");
        }
        if (target == TicketStatus.REJECTED && !ticket.getCreator().getId().equals(operator.getId())
                && !operator.hasRole("ADMIN")) {
            throw new BusinessException(403, "仅提交人或管理员可驳回工单");
        }
        ticket.setStatus(target);
        ticket.setUpdatedTime(LocalDateTime.now());
        if (target == TicketStatus.CLOSED) {
            ticket.setClosedTime(LocalDateTime.now());
        } else {
            ticket.setClosedTime(null);
        }
        ticketRepository.save(ticket);
        String msg = comment != null && !comment.isBlank()
                ? comment : "状态更新为 " + target.getLabel();
        addCommentInternal(ticket, operator, msg);
        logService.log(operator, "UPDATE_STATUS", "TICKET", id,
                "工单 " + ticket.getTicketNo() + " " + current.getLabel() + " -> " + target.getLabel(), request);
        return ticket;
    }

    @Transactional
    public TicketComment addComment(Long id, String content, User author, HttpServletRequest request) {
        Ticket ticket = get(id);
        TicketComment c = addCommentInternal(ticket, author, content);
        logService.log(author, "COMMENT_TICKET", "TICKET", id,
                "评论工单 " + ticket.getTicketNo(), request);
        return c;
    }

    private TicketComment addCommentInternal(Ticket ticket, User author, String content) {
        TicketComment c = new TicketComment();
        c.setTicket(ticket);
        c.setAuthor(author);
        c.setContent(content);
        ticket.setUpdatedTime(LocalDateTime.now());
        return commentRepository.save(c);
    }

    public List<TicketComment> comments(Long id) {
        return commentRepository.findByTicketIdOrderByCreatedTimeAsc(id);
    }

    // ===== 视图映射 =====
    @Transactional(readOnly = true)
    public Map<String, Object> detail(Long id) {
        Ticket t = get(id);
        Map<String, Object> map = baseMap(t);
        map.put("description", t.getDescription());
        // 自定义字段值
        List<Map<String, Object>> customs = t.getCustomValues().stream().map(v -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("fieldName", v.getField().getName());
            m.put("fieldKey", v.getField().getFieldKey());
            m.put("value", v.getFieldValue());
            return m;
        }).collect(Collectors.toList());
        map.put("customValues", customs);
        // 评论
        List<Map<String, Object>> comments = t.getComments().stream()
                .sorted(Comparator.comparing(TicketComment::getCreatedTime))
                .map(c -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", c.getId());
                    m.put("content", c.getContent());
                    m.put("author", c.getAuthor().getUsername());
                    m.put("authorName", c.getAuthor().getFullName());
                    m.put("createdTime", c.getCreatedTime());
                    return m;
                }).collect(Collectors.toList());
        map.put("comments", comments);
        // 附件
        List<Map<String, Object>> attachments = t.getAttachments().stream().map(a -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", a.getId());
            m.put("fileName", a.getFileName());
            m.put("contentType", a.getContentType());
            m.put("size", a.getSize());
            m.put("uploader", a.getUploader().getUsername());
            m.put("uploadTime", a.getUploadTime());
            return m;
        }).collect(Collectors.toList());
        map.put("attachments", attachments);
        return map;
    }

    public Map<String, Object> listItem(Ticket t) {
        Map<String, Object> map = baseMap(t);
        map.put("commentCount", (long) t.getComments().size());
        map.put("attachmentCount", (long) t.getAttachments().size());
        return map;
    }

    private Map<String, Object> baseMap(Ticket t) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", t.getId());
        map.put("ticketNo", t.getTicketNo());
        map.put("title", t.getTitle());
        map.put("status", t.getStatus().name());
        map.put("statusLabel", t.getStatus().getLabel());
        map.put("priority", t.getPriority().name());
        map.put("priorityLabel", t.getPriority().getLabel());
        map.put("type", t.getType() != null ? t.getType().getName() : null);
        map.put("creator", t.getCreator().getUsername());
        map.put("creatorName", t.getCreator().getFullName());
        map.put("assignee", t.getAssignee() != null ? t.getAssignee().getUsername() : null);
        map.put("assigneeName", t.getAssignee() != null ? t.getAssignee().getFullName() : null);
        map.put("createdTime", t.getCreatedTime());
        map.put("updatedTime", t.getUpdatedTime());
        map.put("dueTime", t.getDueTime());
        map.put("closedTime", t.getClosedTime());
        return map;
    }

    private void saveCustomValues(Ticket ticket, Map<String, String> values) {
        for (Map.Entry<String, String> e : values.entrySet()) {
            CustomField field = fieldRepository.findByFieldKey(e.getKey()).orElse(null);
            if (field == null) continue;
            validateFieldValue(field, e.getValue());
            CustomFieldValue v = new CustomFieldValue();
            v.setTicket(ticket);
            v.setField(field);
            v.setFieldValue(e.getValue());
            fieldValueRepository.save(v);
        }
    }

    private void validateFieldValue(CustomField field, String value) {
        if (field.isRequired() && (value == null || value.isBlank())) {
            throw new BusinessException("必填字段未填写: " + field.getName());
        }
        if (value == null || value.isBlank()) return;
        if (field.getDataType() == FieldDataType.NUMBER) {
            try {
                Double.parseDouble(value);
            } catch (NumberFormatException ex) {
                throw new BusinessException("字段 [" + field.getName() + "] 必须是数字");
            }
        }
        if (field.getDataType() == FieldDataType.SELECT) {
            String opts = field.getOptions();
            if (opts != null && !opts.isBlank()
                    && !Arrays.asList(opts.split(",")).contains(value.trim())) {
                throw new BusinessException("字段 [" + field.getName() + "] 的取值不在允许范围内");
            }
        }
    }

    private String generateTicketNo() {
        Long maxId = ticketRepository.findMaxId();
        long next = (maxId == null ? 0L : maxId) + 1;
        java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd");
        return "TK-" + LocalDateTime.now().format(fmt) + "-" + String.format("%04d", next);
    }

    private LocalDateTime parseTime(String s) {
        try {
            return LocalDateTime.parse(s);
        } catch (DateTimeParseException e) {
            try {
                return java.time.LocalDate.parse(s).atStartOfDay();
            } catch (DateTimeParseException ex) {
                throw new BusinessException("日期格式错误: " + s + " (期望 ISO 格式)");
            }
        }
    }
}