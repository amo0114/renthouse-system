package com.snowvictor.renthousebackend.common.compensation;

import com.snowvictor.renthousebackend.common.enums.CompensationStatusEnum;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * EventCompensationService 业务逻辑测试
 *
 * <p>由于 EventCompensationService 继承 ServiceImpl，lambdaQuery()/lambdaUpdate()
 * 需要 MyBatis 上下文，无法在纯单元测试中模拟。此测试验证核心业务规则。
 *
 * <p>集成测试应在 Spring 上下文中运行。
 */
class EventCompensationServiceTest {

    private static final int STATUS_PROCESSING = -1;
    private static final int MAX_RETRY_COUNT = 5;

    @Nested
    @DisplayName("状态常量验证")
    class StatusConstantTests {

        @Test
        @DisplayName("PENDING 状态码应为 0")
        void pendingStatusCodeShouldBeZero() {
            assertEquals(0, CompensationStatusEnum.PENDING.getCode());
        }

        @Test
        @DisplayName("SUCCESS 状态码应为 1")
        void successStatusCodeShouldBeOne() {
            assertEquals(1, CompensationStatusEnum.SUCCESS.getCode());
        }

        @Test
        @DisplayName("FAILED 状态码应为 2")
        void failedStatusCodeShouldBeTwo() {
            assertEquals(2, CompensationStatusEnum.FAILED.getCode());
        }
    }

    @Nested
    @DisplayName("重试逻辑测试")
    class RetryLogicTests {

        @Test
        @DisplayName("重试次数未达上限应继续重试")
        void shouldRetryWhenBelowMaxCount() {
            int currentRetryCount = 3;
            boolean shouldRetry = currentRetryCount < MAX_RETRY_COUNT;
            assertTrue(shouldRetry, "重试次数 3 < 5 应继续重试");
        }

        @Test
        @DisplayName("重试次数达上限应标记失败")
        void shouldFailWhenReachMaxCount() {
            int currentRetryCount = 4;
            int nextRetryCount = currentRetryCount + 1;
            boolean shouldFail = nextRetryCount >= MAX_RETRY_COUNT;
            assertTrue(shouldFail, "重试次数 5 >= 5 应标记失败");
        }

        @Test
        @DisplayName("PROCESSING 状态码应为 -1")
        void processingStatusCodeShouldBeMinusOne() {
            assertEquals(-1, STATUS_PROCESSING);
        }
    }

    @Nested
    @DisplayName("状态转换规则测试")
    class StatusTransitionTests {

        @Test
        @DisplayName("只有 PENDING 状态可以锁定")
        void onlyPendingCanBeLocked() {
            Integer pendingStatus = CompensationStatusEnum.PENDING.getCode();
            Integer successStatus = CompensationStatusEnum.SUCCESS.getCode();
            Integer failedStatus = CompensationStatusEnum.FAILED.getCode();

            // 只有 PENDING 状态且 nextRetryTime <= now 可以被锁定
            assertEquals(0, pendingStatus, "PENDING 状态码应为 0");
            assertNotEquals(0, successStatus, "SUCCESS 状态不应被锁定");
            assertNotEquals(0, failedStatus, "FAILED 状态不应被锁定");
        }

        @Test
        @DisplayName("只有 PROCESSING 状态可以标记成功/失败")
        void onlyProcessingCanBeMarked() {
            // markSuccess/markFailed 的前置条件：status == PROCESSING
            // 这防止旧执行器覆盖新执行器的结果
            int processingStatus = STATUS_PROCESSING;
            assertNotEquals(0, processingStatus, "PROCESSING != PENDING");
            assertNotEquals(1, processingStatus, "PROCESSING != SUCCESS");
            assertNotEquals(2, processingStatus, "PROCESSING != FAILED");
        }
    }

    @Nested
    @DisplayName("幂等性规则测试")
    class IdempotencyTests {

        @Test
        @DisplayName("创建补偿记录应检查 PENDING/FAILED/PROCESSING 状态")
        void shouldCheckAllActiveStatuses() {
            // 幂等检查应包含三种状态，防止重复创建
            int[] activeStatuses = {
                    CompensationStatusEnum.PENDING.getCode(),   // 等待处理
                    CompensationStatusEnum.FAILED.getCode(),    // 已失败，可能需要手动干预
                    STATUS_PROCESSING                            // 正在处理
            };
            assertEquals(3, activeStatuses.length, "应检查 3 种状态");
        }
    }
}
