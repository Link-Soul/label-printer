package com.labelprint.label.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 面单模板实体，对应表 t_label_template。
 */
@Data
@TableName("t_label_template")
public class LabelTemplateEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 模板唯一标识 */
    private String templateId;

    /** 模板名称 */
    private String name;

    /** 模板描述 */
    private String description;

    /** 纸张方向: PORTRAIT 竖版 / LANDSCAPE 横版 */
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

    /** 模板配置 JSON: 元素列表 */
    private String templateConfig;

    /** 画布背景图配置 JSON(fileId/fileKey/opacity)，仅设计器展示，不参与打印 */
    private String backgroundConfig;

    /** 是否启用 */
    private Boolean enabled;

    /** 逻辑删除标记: false 未删除 / true 已删除 */
    private Boolean deletedFlag;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
