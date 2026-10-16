package com.example.qiyegongdan.controller;

import com.example.qiyegongdan.common.ApiResponse;
import com.example.qiyegongdan.dto.TicketDtos;
import com.example.qiyegongdan.entity.User;
import com.example.qiyegongdan.enums.TicketStatus;
import com.example.qiyegongdan.exception.BusinessException;
import com.example.qiyegongdan.security.CurrentUserService;
import com.example.qiyegongdan.service.FileStorageService;
import com.example.qiyegongdan.service.TicketService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    private final TicketService ticketService;
    private final CurrentUserService currentUserService;
    private final FileStorageService fileStorageService;

    public TicketController(TicketService ticketService, CurrentUserService currentUserService,
                            FileStorageService fileStorageService) {
        this.ticketService = ticketService;
        this.currentUserService = currentUserService;
        this.fileStorageService = fileStorageService;
    }

    @PostMapping
    public ApiResponse<Map<String, Object>> create(@Valid @RequestBody TicketDtos.CreateTicketRequest req,
                                                   HttpServletRequest request) {
        User creator = currentUserService.getCurrentUser();
        return ApiResponse.ok(ticketService.detail(ticketService.create(req, creator, request).getId()));
    }

    @GetMapping
    public ApiResponse<Map<String, Object>> list(@RequestParam(required = false) String keyword,
                                                 @RequestParam(required = false) String status,
                                                 @RequestParam(required = false) String priority,
                                                 @RequestParam(required = false) Long typeId,
                                                 @RequestParam(required = false) Long assigneeId,
                                                 @RequestParam(required = false) Long creatorId,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "10") int size) {
        // 数据级权限：非 admin/manager 仅能查看本人创建或分配给的工单
        Page<Map<String, Object>> result = ticketService.listScoped(keyword, status, priority, typeId,
                assigneeId, creatorId, currentUserService.getCurrentUser(),
                PageRequest.of(page, size, Sort.by("id").descending()));
        return ApiResponse.ok(Map.of("items", result.getContent(), "total", result.getTotalElements(),
                "totalPages", result.getTotalPages()));
    }

    @GetMapping("/my")
    public ApiResponse<Map<String, Object>> my(@RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "10") int size) {
        Long uid = currentUserService.getCurrentUserId();
        Page<Map<String, Object>> result = ticketService.list(null, null, null, null, null, uid,
                PageRequest.of(page, size, Sort.by("id").descending()));
        return ApiResponse.ok(Map.of("items", result.getContent(), "total", result.getTotalElements(),
                "totalPages", result.getTotalPages()));
    }

    @GetMapping("/assigned")
    public ApiResponse<Map<String, Object>> assigned(@RequestParam(defaultValue = "0") int page,
                                                     @RequestParam(defaultValue = "10") int size) {
        Long uid = currentUserService.getCurrentUserId();
        Page<Map<String, Object>> result = ticketService.list(null, null, null, null, uid, null,
                PageRequest.of(page, size, Sort.by("id").descending()));
        return ApiResponse.ok(Map.of("items", result.getContent(), "total", result.getTotalElements(),
                "totalPages", result.getTotalPages()));
    }

    @GetMapping("/{id}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable Long id) {
        ticketService.assertCanAccess(id, currentUserService.getCurrentUser(), "查看");
        return ApiResponse.ok(ticketService.detail(id));
    }

    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    @PostMapping("/{id}/assign")
    public ApiResponse<Map<String, Object>> assign(@PathVariable Long id,
                                                   @RequestBody TicketDtos.AssignRequest req,
                                                   HttpServletRequest request) {
        if (req.assigneeId() == null) throw new BusinessException("specify assigneeId");
        User op = currentUserService.getCurrentUser();
        ticketService.assign(id, req.assigneeId(), op, request);
        return ApiResponse.ok(ticketService.detail(id));
    }

    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    @PostMapping("/{id}/auto-assign")
    public ApiResponse<Map<String, Object>> autoAssign(@PathVariable Long id, HttpServletRequest request) {
        User op = currentUserService.getCurrentUser();
        ticketService.autoAssign(id, op, request);
        return ApiResponse.ok(ticketService.detail(id));
    }

    @PostMapping("/{id}/status")
    public ApiResponse<Map<String, Object>> transition(@PathVariable Long id,
                                                       @Valid @RequestBody TicketDtos.StateRequest req,
                                                       HttpServletRequest request) {
        User op = currentUserService.getCurrentUser();
        TicketStatus target;
        try {
            target = TicketStatus.valueOf(req.status().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BusinessException("非法状态: " + req.status());
        }
        ticketService.transition(id, target, req.comment(), op, request);
        return ApiResponse.ok(ticketService.detail(id));
    }

    @PostMapping("/{id}/comments")
    public ApiResponse<Map<String, Object>> comment(@PathVariable Long id,
                                                    @Valid @RequestBody TicketDtos.CommentRequest req,
                                                    HttpServletRequest request) {
        User op = currentUserService.getCurrentUser();
        ticketService.assertCanAccess(id, op, "评论");
        ticketService.addComment(id, req.content(), op, request);
        return ApiResponse.ok(ticketService.detail(id));
    }

    @PostMapping("/{id}/attachments")
    public ApiResponse<Map<String, Object>> upload(@PathVariable Long id,
                                                   @RequestParam("file") MultipartFile file,
                                                   HttpServletRequest request) {
        User op = currentUserService.getCurrentUser();
        ticketService.assertCanAccess(id, op, "上传附件");
        var ticket = ticketService.get(id);
        fileStorageService.store(file, ticket, op);
        return ApiResponse.ok(ticketService.detail(id));
    }

    @GetMapping("/{id}/attachments/{attachmentId}/file")
    public ResponseEntity<Resource> download(@PathVariable Long id, @PathVariable Long attachmentId) {
        ticketService.assertCanAccess(id, currentUserService.getCurrentUser(), "下载附件");
        var attachment = fileStorageService.get(attachmentId);
        Resource resource = fileStorageService.load(attachment.getStoredName());
        String encoded = URLEncoder.encode(attachment.getFileName(), StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(
                        attachment.getContentType() != null ? attachment.getContentType() : "application/octet-stream"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
                .body(resource);
    }
}