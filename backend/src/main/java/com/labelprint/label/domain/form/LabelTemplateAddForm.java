package com.labelprint.label.domain.form;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * 面单模板新增表单。
 */
@Data
public class LabelTemplateAddForm {

    @NotBlank(message = "模板标识不能为空")
    @Size(max = 64, message = "模板标识长度不能超过64")
    private String templateId;

    @NotBlank(message = "模板名称不能为空")
    @Size(max = 128, message = "模板名称长度不能超过128")
    private String name;

    @Size(max = 512, message = "模板描述长度不能超过512")
    private String description;

    @NotBlank(message = "纸张方向不能为空")
    private String paperOrientation;

    /** 纸张宽（mm 或 pt） */
    private BigDecimal paperWidth;

    /** 纸张高（mm 或 pt） */
    private BigDecimal paperHeight;

    /** 纸张单位: mm / pt */
    private String paperUnit;

    @Size(max = 256, message = "实体类名长度不能超过256")
    private String rootEntityClass;

    @Size(max = 256, message = "数据源长度不能超过256")
    private String dataSource;

    /** 模板配置 JSON（元素数组） */
    private String templateConfig;

    /** 画布背景图配置 JSON(fileId/fileKey/opacity)，仅设计器展示 */
    private String backgroundConfig;

    /** 是否启用 */
    private Boolean enabled;
}
