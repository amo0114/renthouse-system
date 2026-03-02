package com.snowvictor.renthousebackend.common.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 操作日志注解
 * 标注在Controller方法上，自动记录操作日志
 *
 * @author MoYuan
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface OperLog {

    /**
     * 操作模块
     */
    String module();

    /**
     * 操作描述
     */
    String operation();

    /**
     * 是否记录请求参数（默认记录）
     */
    boolean saveParams() default true;

    /**
     * 是否记录返回结果（默认记录）
     */
    boolean saveResult() default true;
}
