package com.snowvictor.renthousebackend.common.exception;

import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.common.result.Result;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotRoleException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * GlobalExceptionHandler 测试
 * 测试 P0 新增的异常处理器
 *
 * 注意：使用真实异常对象而非 Mock，避免泛型类型问题
 */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Nested
    @DisplayName("新增异常处理器测试")
    class NewExceptionHandlersTests {

        @Test
        @DisplayName("ConstraintViolationException 应返回 400 错误")
        void shouldHandleConstraintViolationException() {
            // Given - 使用真实的 ConstraintViolationException
            Set<ConstraintViolation<?>> violations = new HashSet<>();
            ConstraintViolationException exception = new ConstraintViolationException("校验失败", violations);

            // When
            Result<?> result = handler.handleConstraintViolationException(exception);

            // Then
            assertNotNull(result);
            assertEquals(ResultCode.BAD_REQUEST.getCode(), result.getCode());
        }

        @Test
        @DisplayName("ConstraintViolationException 包含违规信息时应显示")
        void shouldHandleConstraintViolationExceptionWithViolations() {
            // Given - 使用简单的字符串模拟
            Set<ConstraintViolation<?>> violations = new HashSet<>();
            ConstraintViolationException exception = new ConstraintViolationException("name: 不能为空", violations);

            // When
            Result<?> result = handler.handleConstraintViolationException(exception);

            // Then
            assertNotNull(result);
            assertEquals(ResultCode.BAD_REQUEST.getCode(), result.getCode());
        }

        @Test
        @DisplayName("MissingServletRequestParameterException 应返回缺少参数错误")
        void shouldHandleMissingServletRequestParameterException() {
            // Given - 使用真实异常构造函数
            MissingServletRequestParameterException exception =
                    new MissingServletRequestParameterException("userId", "Long");

            // When
            Result<?> result = handler.handleMissingServletRequestParameterException(exception);

            // Then
            assertNotNull(result);
            assertEquals(ResultCode.BAD_REQUEST.getCode(), result.getCode());
            assertTrue(result.getMessage().contains("userId"));
        }

        @Test
        @DisplayName("HttpMessageNotReadableException 应返回请求体格式错误")
        void shouldHandleHttpMessageNotReadableException() {
            // Given - 使用简单构造函数
            HttpMessageNotReadableException exception =
                    new HttpMessageNotReadableException("JSON parse error", (org.springframework.http.HttpInputMessage) null);

            // When
            Result<?> result = handler.handleHttpMessageNotReadableException(exception);

            // Then
            assertNotNull(result);
            assertEquals(ResultCode.BAD_REQUEST.getCode(), result.getCode());
            assertTrue(result.getMessage().contains("JSON"));
        }

        @Test
        @DisplayName("MaxUploadSizeExceededException 应返回文件过大提示")
        void shouldHandleMaxUploadSizeExceededException() {
            MaxUploadSizeExceededException exception = new MaxUploadSizeExceededException(1024);

            Result<?> result = handler.handleMaxUploadSizeExceededException(exception);

            assertNotNull(result);
            assertEquals(ResultCode.BAD_REQUEST.getCode(), result.getCode());
            assertTrue(result.getMessage().contains("上传文件过大"));
        }

        @Test
        @DisplayName("异常处理器应正常处理空消息")
        void shouldHandleNullExceptionMessage() {
            // Given
            BusinessException exception = new BusinessException(ResultCode.SYSTEM_ERROR);

            // When
            Result<?> result = handler.handleBusinessException(exception);

            // Then
            assertNotNull(result);
            assertEquals(ResultCode.SYSTEM_ERROR.getCode(), result.getCode());
        }
    }

    @Nested
    @DisplayName("已有异常处理器测试")
    class ExistingExceptionHandlersTests {

        @Test
        @DisplayName("BusinessException 应返回业务错误码")
        void shouldHandleBusinessException() {
            // Given
            BusinessException exception = new BusinessException(ResultCode.HOUSE_NOT_FOUND);

            // When
            Result<?> result = handler.handleBusinessException(exception);

            // Then
            assertNotNull(result);
            assertEquals(ResultCode.HOUSE_NOT_FOUND.getCode(), result.getCode());
            assertEquals(ResultCode.HOUSE_NOT_FOUND.getMessage(), result.getMessage());
        }

        @Test
        @DisplayName("BusinessException 带自定义消息应返回自定义消息")
        void shouldHandleBusinessExceptionWithCustomMessage() {
            // Given
            BusinessException exception = new BusinessException(ResultCode.PARAM_ERROR, "参数不能为空");

            // When
            Result<?> result = handler.handleBusinessException(exception);

            // Then
            assertNotNull(result);
            assertEquals(ResultCode.PARAM_ERROR.getCode(), result.getCode());
            assertTrue(result.getMessage().contains("参数不能为空"));
        }

        @Test
        @DisplayName("NotLoginException 应返回未登录错误")
        void shouldHandleNotLoginException() {
            // Given - 使用 Sa-Token 提供的常量创建异常
            NotLoginException exception = new NotLoginException(NotLoginException.NOT_TOKEN, "", "");

            // When
            Result<?> result = handler.handleNotLoginException(exception);

            // Then
            assertNotNull(result);
            assertEquals(ResultCode.UNAUTHORIZED.getCode(), result.getCode());
        }

        @Test
        @DisplayName("NotLoginException TOKEN_TIMEOUT 应返回未登录错误")
        void shouldHandleTokenTimeoutException() {
            // Given
            NotLoginException exception = new NotLoginException(NotLoginException.TOKEN_TIMEOUT, "", "");

            // When
            Result<?> result = handler.handleNotLoginException(exception);

            // Then
            assertNotNull(result);
            assertEquals(ResultCode.UNAUTHORIZED.getCode(), result.getCode());
        }

        @Test
        @DisplayName("NotPermissionException 应返回无权限错误")
        void shouldHandleNotPermissionException() {
            // Given
            NotPermissionException exception = new NotPermissionException("无权限");

            // When
            Result<?> result = handler.handleNotPermissionException(exception);

            // Then
            assertNotNull(result);
            assertEquals(ResultCode.FORBIDDEN.getCode(), result.getCode());
        }

        @Test
        @DisplayName("NotRoleException 应返回角色不足错误")
        void shouldHandleNotRoleException() {
            // Given
            NotRoleException exception = new NotRoleException("角色不足");

            // When
            Result<?> result = handler.handleNotRoleException(exception);

            // Then
            assertNotNull(result);
            assertEquals(ResultCode.FORBIDDEN.getCode(), result.getCode());
        }
    }

    @Nested
    @DisplayName("错误码存在性测试")
    class ResultCodeTests {

        @Test
        @DisplayName("验证相关错误码存在")
        void relevantResultCodesShouldExist() {
            // 验证错误码存在
            assertNotNull(ResultCode.BAD_REQUEST, "BAD_REQUEST 错误码应存在");
            assertNotNull(ResultCode.UNAUTHORIZED, "UNAUTHORIZED 错误码应存在");
            assertNotNull(ResultCode.FORBIDDEN, "FORBIDDEN 错误码应存在");
            assertNotNull(ResultCode.HOUSE_NOT_FOUND, "HOUSE_NOT_FOUND 错误码应存在");
            assertNotNull(ResultCode.HOUSE_NO_PERMISSION, "HOUSE_NO_PERMISSION 错误码应存在");
        }
    }
}
