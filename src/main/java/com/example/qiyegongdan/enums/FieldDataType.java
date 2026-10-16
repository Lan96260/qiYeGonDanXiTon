package com.example.qiyegongdan.enums;

/** 自定义字段数据类型 */
public enum FieldDataType {
    TEXT("文本"),
    NUMBER("数字"),
    DATE("日期"),
    BOOLEAN("布尔"),
    SELECT("下拉选择");

    private final String label;

    FieldDataType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}