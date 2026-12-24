package com.labelprint.label.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 面单模板元素类型枚举。
 */
@Getter
@AllArgsConstructor
public enum LabelElementTypeEnum {

    /** 动态文本（绑定数据字段） */
    TEXT("TEXT", "文本"),
    /** 条形码 */
    BARCODE("BARCODE", "条形码"),
    /** 图片 */
    IMAGE("IMAGE", "图片"),
    /** 固定文本 */
    FIXED_TEXT("FIXED_TEXT", "固定文本");

    private final String value;

    private final String desc;
}
