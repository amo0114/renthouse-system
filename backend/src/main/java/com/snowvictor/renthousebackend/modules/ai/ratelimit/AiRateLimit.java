package com.snowvictor.renthousebackend.modules.ai.ratelimit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * AI 限流注解。
 * <p>
 * 默认按当前登录用户 ID 维度做 QPS 限流 + 日 Token 配额前置校验。
 * 未登录请求直接放行（由上层鉴权拦截）。
 * </p>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AiRateLimit {

    /** 是否启用 QPS 限流（默认 true） */
    boolean qpsCheck() default true;

    /** 是否启用日 Token 配额前置校验（默认 true） */
    boolean tokenCheck() default true;
}
