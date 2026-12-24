package com.labelprint.label.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 面单数据源注解（方法级别）。
 * 标记一个 public 方法为面单模板数据来源：
 * 入参 List&lt;String&gt;，返回 List&lt;T&gt;（T 标注 @LabelData）。
 * 只有被标注的方法才可作为 dataSource 绑定，打印时也只允许反射调用这类方法。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface LabelDataSource {

    /** 数据源描述（仅用于前端展示） */
    String value() default "";
}
