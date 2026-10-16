package com.example.qiyegongdan.enums;

/**
 * 工单状态流转全流程
 */
public enum TicketStatus {
    NEW("新建"),           // 已创建，尚未分配
    ASSIGNED("已分配"),     // 已分配给处理人
    IN_PROGRESS("处理中"),  // 处理人正在处理
    PENDING_CUSTOMER("待反馈"), // 等待客户/提交人反馈
    RESOLVED("已解决"),     // 已解决，待确认关闭
    CLOSED("已关闭"),       // 已关闭
    REJECTED("已驳回");     // 已驳回

    private final String label;

    TicketStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
    
    /** 是否允许从当前状态迁移到目标状态（定义了工单生命周期流转规则） */
    public boolean canTransitionTo(TicketStatus target) {
        if (this == target) return true;
        return switch (this) {
            case NEW -> target == ASSIGNED || target == REJECTED || target == CLOSED;
            case ASSIGNED -> target == IN_PROGRESS || target == PENDING_CUSTOMER
                    || target == ASSIGNED || target == REJECTED || target == CLOSED;
            case IN_PROGRESS -> target == PENDING_CUSTOMER || target == RESOLVED
                    || target == ASSIGNED || target == REJECTED || target == CLOSED;
            case PENDING_CUSTOMER -> target == IN_PROGRESS || target == RESOLVED || target == CLOSED;
            case RESOLVED -> target == CLOSED || target == IN_PROGRESS;
            case REJECTED -> target == ASSIGNED || target == CLOSED;
            case CLOSED -> target == IN_PROGRESS; // 重新开启
        };
    }
}