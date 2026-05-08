package com.snowvictor.renthousebackend.common.config;

import cn.dev33.satoken.context.SaTokenContextForThreadLocal;
import cn.dev33.satoken.strategy.SaStrategy;
import cn.dev33.satoken.servlet.model.SaRequestForServlet;
import cn.dev33.satoken.servlet.model.SaResponseForServlet;
import cn.dev33.satoken.servlet.model.SaStorageForServlet;
import jakarta.servlet.DispatcherType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.servlet.HandlerInterceptor;

import java.lang.reflect.Constructor;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Sa-Token 地图接口白名单测试")
class SaTokenConfigMapWhitelistTest {

    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

    @Test
    @DisplayName("游客访问 /map/district/tree 应被白名单放行")
    void shouldAllowAnonymousAccessToDistrictTree() {
        assertPathAllowed("/map/district/tree");
    }

    @Test
    @DisplayName("游客访问 /map/tips 应被白名单放行")
    void shouldAllowAnonymousAccessToTips() {
        assertPathAllowed("/map/tips");
    }

    @Test
    @DisplayName("游客访问 /map/regeo 应被白名单放行")
    void shouldAllowAnonymousAccessToRegeo() {
        assertPathAllowed("/map/regeo");
    }

    private void assertPathAllowed(String path) {
        SaStrategy.me.routeMatcher = (pattern, currentPath) -> PATH_MATCHER.match(pattern, currentPath);
        HandlerInterceptor guard = createGuard();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setDispatcherType(DispatcherType.REQUEST);
        MockHttpServletResponse response = new MockHttpServletResponse();
        SaTokenContextForThreadLocal context = new SaTokenContextForThreadLocal();
        context.setContext(
                new SaRequestForServlet(request),
                new SaResponseForServlet(response),
                new SaStorageForServlet(request)
        );

        try {
            assertDoesNotThrow(() -> {
                boolean allowed = guard.preHandle(request, response, new Object());
                assertTrue(allowed, () -> "Expected path to be allowed: " + path);
            });
        } finally {
            context.clearContext();
        }
    }

    private HandlerInterceptor createGuard() {
        try {
            Class<?> guardClass = Class.forName(
                    "com.snowvictor.renthousebackend.common.config.SaTokenConfig$SaInterceptorAsyncGuard");
            Constructor<?> constructor = guardClass.getDeclaredConstructor();
            constructor.setAccessible(true);
            return (HandlerInterceptor) constructor.newInstance();
        } catch (Exception e) {
            throw new RuntimeException("Failed to instantiate SaInterceptorAsyncGuard", e);
        }
    }
}
