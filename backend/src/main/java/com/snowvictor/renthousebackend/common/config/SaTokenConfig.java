package com.snowvictor.renthousebackend.common.config;

import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.router.SaRouter;
import cn.dev33.satoken.stp.StpUtil;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * <p>
 * Sa-Token 配置类
 * 配置路由拦截规则
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Configuration
public class SaTokenConfig implements WebMvcConfigurer {

    /**
     * 注册 Sa-Token 拦截器
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new SaInterceptor(handle -> {
                    SaRouter.match("/**")
                            // 排除不需要登录的路径
                            .notMatch(
                                    // 认证相关（登录、注册不需要Token）
                                    "/auth/login",
                                    "/auth/register",
                                    "/auth/captcha",
                                    // "/auth/debugToken",  // 安全风险：调试接口不应公开，已移除白名单

                                    // 字典公开接口
                                    "/dict/list/**",
                                    "/dict/children/**",

                                    // 房源公开浏览接口
                                    // H5 当前将首页统计、附近房源、房源详情都作为游客可访问页面，
                                    // 这里必须与前端路由保持一致，否则公共页面上的并行请求会误触发未登录跳转。
                                    "/house/page",
                                    "/house/search",
                                    "/house/home-stats",
                                    "/house/nearby",
                                    "/house/*",

                                    // AI 流式接口（SSE 异步线程无法访问 Sa-Token ThreadLocal，
                                    // 鉴权在 Servlet 线程进入 Controller 前已完成）
                                    "/ai/stream",
                                    "/ai/stream/v2",

                                    // Swagger 文档
                                    "/doc.html",
                                    "/v3/api-docs/**",
                                    "/swagger-ui/**",
                                    "/swagger-resources/**",
                                    "/webjars/**",
                                    "/favicon.ico",

                                    // 静态资源
                                    "/static/**",
                                    "/public/**",

                                    // 健康检查
                                    "/actuator/**",
                                    "/error"
                            )
                            // 需要登录
                            .check(r -> StpUtil.checkLogin());
                    SaRouter.match("/admin/**")
                            .check(r -> StpUtil.checkRole("ADMIN"));
                }))
                .addPathPatterns("/**")
                // SSE 流式接口：异步 dispatch 时 Sa-Token ThreadLocal 已失效，
                // 必须在 Spring MVC 拦截器层面彻底排除，仅靠 SaRouter.notMatch 不够
                // （因为 SaInterceptor 进入 handle 时就要读 SaHolder.getRequest()）
                .excludePathPatterns("/ai/stream", "/ai/stream/v2")
                .order(-100);
    }
}

