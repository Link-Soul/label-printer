package com.labelprint.label.domain.form;

import lombok.Data;

/**
 * 面单模板分页查询表单。
 */
@Data
public class LabelTemplateQueryForm {

    /** 模板标识（模糊匹配） */
    private String templateId;

    /** 模板名称（模糊匹配） */
    private String name;

    /** 是否启用 */
    private Boolean enabled;

    private Long pageNum = 1L;

    private Long pageSize = 10L;
}
