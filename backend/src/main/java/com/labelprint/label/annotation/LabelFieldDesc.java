package com.labelprint.label.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 面单字段释义注解（字段级别）。
 * 定义可绑定字段的中文名、排序与设计器预览示例值。
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface LabelFieldDesc {

    /** 字段释义（设计器字段下拉展示名） */
    String value();

    /** 排序 */
    int order() default 0;

    /** 示例值（预览值）：设计器里文本/条码预览与条码宽度换算使用 */
    String previewValue() default "";
}
