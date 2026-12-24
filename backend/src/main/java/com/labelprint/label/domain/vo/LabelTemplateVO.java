package com.labelprint.label.domain.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 面单模板 VO（模板管理列表/详情返回）。
 */
@Data
public class LabelTemplateVO {

    private Long id;

    private String templateId;

    private String name;

    private String description;

    private String paperOrientation;

    private BigDecimal paperWidth;

    private BigDecimal paperHeight;

    private String paperUnit;

    private String rootEntityClass;

    private String dataSource;

    /** 模板配置 JSON（IMAGE 元素已回填 imageUrl 预览地址） */
    private String templateConfig;

    /** 画布背景图配置 JSON */
    private String backgroundConfig;

    private Boolean enabled;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
