package com.snowvictor.renthousebackend.common.config;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.router.SaRouter;
import cn.dev33.satoken.stp.StpUtil;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.PrintWriter;

/**
 * Sa-Token 配置类
 * <p>
 * 用 SaInterceptorAsyncGuard 包装 SaInterceptor，处理：
 * <ul>
 *   <li>DispatcherType.ASYNC + SSE 路径：短路（避免 SaHolder.getRequest() 在异步线程上失效）</li>
 *   <li>SSE 端点鉴权失败：返回真实 HTTP 401（避免前端把 200+code=401 当空流）</li>
 *   <li>路径判断剥离 contextPath（兼容网关前缀）</li>
 * </ul>
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Configuration
public class SaTokenConfig implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new SaInterceptorAsyncGuard())
                .addPathPatterns("/**")
                .order(-100);
        // 注意：不再 excludePathPatterns /ai/stream*，由守卫层在 ASYNC dispatch 时短路
    }

    /**
     * SaInterceptor 守卫层：
     * <ol>
     *   <li>REQUEST 阶段：委托 SaInterceptor 走原有 notMatch + check 逻辑</li>
     *   <li>ASYNC 阶段 + SSE 路径：短路放行（SaHolder.getRequest() 在异步线程上不可用）</li>
     *   <li>SSE 路径鉴权失败：返回真实 HTTP 401 + JSON body</li>
     * </ol>
     */
    private static class SaInterceptorAsyncGuard implements HandlerInterceptor {

        private final SaInterceptor delegate = new SaInterceptor(handle -> {
            SaRouter.match("/**")
                    .notMatch(
                            // 认证相关（登录、注册不需要Token）
                            "/auth/login",
                            "/auth/register",
                            "/auth/captcha",
                            // "/auth/debugToken",  // 安全风险：调试接口不应公开，已移除白名单

                            // 字典公开接口
                            "/dict/list/**",
                            "/dict/children/**",

                            // 地图公开查询接口
                            "/map/district/tree",
                            "/map/tips",
                            "/map/regeo",

                            // 房源公开浏览接口
                            // H5 当前将首页统计、附近房源、房源详情都作为游客可访问页面，
                            // 这里必须与前端路由保持一致，否则公共页面上的并行请求会误触发未登录跳转。
                            "/house/page",
                            "/house/search",
                            "/house/home-stats",
                            "/house/nearby",
                            "/house/*",

                            // 注意：/ai/stream/v2 不再在 notMatch 中
                            // 由守卫层处理 ASYNC dispatch 短路 + REQUEST 阶段正常鉴权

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

                            // 演示数据生成器（HTML 控制台），调用 /admin/demo/* 时仍需 admin 登录
                            "/seed.html",

                            // 健康检查
                            "/actuator/**",
                            "/error"
                    )
                    .check(r -> StpUtil.checkLogin());
            SaRouter.match("/admin/**")
                    .check(r -> StpUtil.checkRole("ADMIN"));
        });

        /**
         * 翻译范围：仅 {@link NotLoginException} → 真实 HTTP 401。
         * Sa-Token 的 NotRoleException / NotPermissionException 不被本守卫捕获，
         * 仍走项目 GlobalExceptionHandler 的 200+code=403 契约。
         * 该约束仅在 admin × SSE 端点交叉时才有意义；当前 API 表面无此场景。
         */
        @Override
        public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler)
                throws Exception {
            // ① ASYNC dispatch 短路：仅 SSE 端点放行，其余非 SSE 的 ASYNC 继续走正常拦截器
            //    ⚠️ 必须用 && isSseEndpoint(req) 限定后才 return true。
            //    错误写法 return isSseEndpoint(req); 会在非 SSE ASYNC 时返回 false 直接阻塞请求。
            if (req.getDispatcherType() == DispatcherType.ASYNC && isSseEndpoint(req)) {
                return true;
            }

            try {
                return delegate.preHandle(req, res, handler);
            } catch (NotLoginException e) {
                // ② SSE 端点：返回真实 HTTP 401，前端 response.ok === false 走错误分支
                if (isSseEndpoint(req)) {
                    res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    res.setContentType("application/json;charset=UTF-8");
                    PrintWriter writer = res.getWriter();
                    writer.write("{\"code\":401,\"message\":\"未登录或登录已失效\"}");
                    writer.flush();
                    return false;
                }
                throw e;  // 非 SSE：保持原约定，由 GlobalExceptionHandler 处理为 200+code=401
            }
        }

        /** 路径判断剥离 contextPath（P4：兼容网关前缀）；精确边界避免 /ai/stream-debug 类同前缀误判 */
        private static boolean isSseEndpoint(HttpServletRequest req) {
            String path = req.getRequestURI();
            String ctx = req.getContextPath();
            if (ctx != null && !ctx.isEmpty() && path.startsWith(ctx)) {
                path = path.substring(ctx.length());
            }
            return path.equals("/ai/stream") || path.startsWith("/ai/stream/");
        }
    }
}
