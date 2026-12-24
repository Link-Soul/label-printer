package com.labelprint.label.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 面单数据对象注解（类型级别）。
 * 标注在数据源方法返回的 List&lt;T&gt; 的 T 上，作为类型守卫：
 * 未标注该注解的类（String、Map、普通业务类）不会被当成可绑定字段来源。
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface LabelData {

    /** 面单数据对象描述（仅用于展示） */
    String value() default "";
}
