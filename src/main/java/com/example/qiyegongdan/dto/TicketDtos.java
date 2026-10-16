package com.example.qiyegongdan.dto;

import jakarta.validation.constraints.NotBlank;

import java.util.List;
import java.util.Map;

/** 工单相关 DTO */
public final class TicketDtos {

    private TicketDtos() {
    }

    public record CustomValueDto(String fieldKey, String value) {
    }

    public record CreateTicketRequest(
            @NotBlank(message = "标题不能为空") String title,
            String description,
            String priority,
            Long typeId,
            Long assigneeId,       // 可选：手动指定处理人；为空时自动分配
            String dueTime,        // 可选：ISO 时间
            Map<String, String> customValues) {
    }

    public record AssignRequest(Long assigneeId) {
    }

    public record StateRequest(
            @NotBlank(message = "目标状态不能为空") String status,
            String comment) {
    }

    public record CommentRequest(
            @NotBlank(message = "评论内容不能为空") String content) {
    }

    public record AutoAssignStats() {
    }
}