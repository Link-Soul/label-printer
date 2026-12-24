package com.labelprint.label.domain.form;

import lombok.Data;
import lombok.EqualsAndHashCode;

import javax.validation.constraints.NotNull;

/**
 * 面单模板更新表单。
 */
@EqualsAndHashCode(callSuper = true)
@Data
public class LabelTemplateUpdateForm extends LabelTemplateAddForm {

    @NotNull(message = "ID不能为空")
    private Long id;
}
