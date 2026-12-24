package com.labelprint.label.domain.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 面单模板定义 DTO（打印引擎输入）。
 */
@Data
public class LabelTemplateDTO {

    /** 模板唯一标识 templateId */
    private String id;

    /** 模板名称 */
    private String name;

    /** 模板描述 */
    private String description;

    /** 纸张方向: PORTRAIT / LANDSCAPE */
    private String paperOrientation;

    /** 纸张宽 */
    private BigDecimal paperWidth;

    /** 纸张高 */
    private BigDecimal paperHeight;

    /** 纸张单位: mm / pt */
    private String paperUnit;

    /** 根实体类全限定名 */
    private String rootEntityClass;

    /** 数据源方法引用（beanName.methodName） */
    private String dataSource;

    /** 元素列表 */
    private List<LabelElementDTO> elements;
}
