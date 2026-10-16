package com.example.qiyegongdan.entity;

import com.example.qiyegongdan.enums.FieldDataType;
import jakarta.persistence.*;

@Entity
@Table(name = "custom_fields")
public class CustomField {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 展示名称 */
    @Column(nullable = false, length = 100)
    private String name;

    /** 字段标识（表单提交时的 key） */
    @Column(nullable = false, unique = true, length = 100)
    private String fieldKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private FieldDataType dataType = FieldDataType.TEXT;

    @Column(nullable = false)
    private boolean required = false;

    /** SELECT 类型的候选选项，逗号分隔 */
    @Column(length = 1000)
    private String options;

    @Column(nullable = false)
    private boolean active = true;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getFieldKey() { return fieldKey; }
    public void setFieldKey(String fieldKey) { this.fieldKey = fieldKey; }
    public FieldDataType getDataType() { return dataType; }
    public void setDataType(FieldDataType dataType) { this.dataType = dataType; }
    public boolean isRequired() { return required; }
    public void setRequired(boolean required) { this.required = required; }
    public String getOptions() { return options; }
    public void setOptions(String options) { this.options = options; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}