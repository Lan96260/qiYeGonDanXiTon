package com.example.qiyegongdan.entity;

import jakarta.persistence.*;

/**
 * 工单自定义字段值（动态表单）——Ticket 与 CustomField 的关系值对象
 */
@Entity
@Table(name = "custom_field_values", indexes = @Index(name = "idx_cfv_ticket", columnList = "ticket_id"))
public class CustomFieldValue {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ticket_id", nullable = false)
    private Ticket ticket;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "field_id", nullable = false)
    private CustomField field;

    /** value 是 SQL 保留字，故列名使用 field_value */
    @Column(name = "field_value", length = 2000)
    private String fieldValue;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Ticket getTicket() { return ticket; }
    public void setTicket(Ticket ticket) { this.ticket = ticket; }
    public CustomField getField() { return field; }
    public void setField(CustomField field) { this.field = field; }
    public String getFieldValue() { return fieldValue; }
    public void setFieldValue(String fieldValue) { this.fieldValue = fieldValue; }
}