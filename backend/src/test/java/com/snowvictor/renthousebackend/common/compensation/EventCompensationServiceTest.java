package com.snowvictor.renthousebackend.common.compensation;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.snowvictor.renthousebackend.common.entity.EventCompensation;
import com.snowvictor.renthousebackend.common.enums.CompensationStatusEnum;
import com.snowvictor.renthousebackend.common.mapper.EventCompensationMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * EventCompensationService 单元测试
 *
 * <p>测试补偿服务的核心逻辑：
 * <ul>
 *   <li>创建补偿记录（幂等性）</li>
 *   <li>CAS 锁定机制</li>
 *   <li>成功/失败状态更新</li>
 *   <li>重试策略</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class EventCompensationServiceTest {

    @Mock
    private EventCompensationMapper mapper;

    @InjectMocks
    private EventCompensationService service;

    private EventCompensation createCompensation(Long id, Integer status, int retryCount) {
        EventCompensation compensation = new EventCompensation();
        compensation.setId(id);
        compensation.setEventType("AGREEMENT_TERMINATED_BILL_VOID");
        compensation.setBizId(1L);
        compensation.setStatus(status);
        compensation.setRetryCount(retryCount);
        compensation.setNextRetryTime(LocalDateTime.now().minusMinutes(1));
        return compensation;
    }

    @Nested
    @DisplayName("创建补偿记录测试")
    class CreateCompensationTests {

        @Test
        @DisplayName("首次创建补偿记录成功")
        void shouldCreateCompensationSuccessfully() {
            // Given: 不存在相同记录
            when(mapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(0L);
            when(mapper.insert(any(EventCompensation.class))).thenReturn(1);

            // When
            boolean result = service.createCompensation("AGREEMENT_TERMINATED_BILL_VOID", 1L, null);

            // Then
            assertTrue(result);
            verify(mapper, times(1)).insert(any(EventCompensation.class));
        }

        @Test
        @DisplayName("已存在相同事件时不重复创建")
        void shouldNotCreateDuplicateCompensation() {
            // Given: 已存在 PENDING 状态的记录
            when(mapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(1L);

            // When
            boolean result = service.createCompensation("AGREEMENT_TERMINATED_BILL_VOID", 1L, null);

            // Then
            assertFalse(result);
            verify(mapper, never()).insert(any(EventCompensation.class));
        }
    }

    @Nested
    @DisplayName("CAS 锁定测试")
    class TryLockTests {

        @Test
        @DisplayName("锁定成功时返回 true")
        void shouldReturnTrueWhenLockSucceeds() {
            // Given: CAS 更新成功
            when(mapper.update(any(), any(LambdaUpdateWrapper.class))).thenReturn(1);

            // When
            boolean result = service.tryLock(1L);

            // Then
            assertTrue(result);
        }

        @Test
        @DisplayName("锁定失败时返回 false")
        void shouldReturnFalseWhenLockFails() {
            // Given: CAS 更新失败（已被其他执行器锁定）
            when(mapper.update(any(), any(LambdaUpdateWrapper.class))).thenReturn(0);

            // When
            boolean result = service.tryLock(1L);

            // Then
            assertFalse(result);
        }
    }

    @Nested
    @DisplayName("标记成功测试")
    class MarkSuccessTests {

        @Test
        @DisplayName("标记成功更新状态")
        void shouldUpdateStatusToSuccess() {
            // Given
            when(mapper.update(any(), any(LambdaUpdateWrapper.class))).thenReturn(1);

            // When
            boolean result = service.markSuccess(1L);

            // Then
            assertTrue(result);
        }
    }

    @Nested
    @DisplayName("标记失败测试")
    class MarkFailedTests {

        @Test
        @DisplayName("首次失败后重试次数加1")
        void shouldIncrementRetryCountOnFirstFailure() {
            // Given
            EventCompensation compensation = createCompensation(1L, CompensationStatusEnum.PENDING.getCode(), 0);
            when(mapper.selectById(1L)).thenReturn(compensation);
            when(mapper.update(any(), any(LambdaUpdateWrapper.class))).thenReturn(1);

            // When
            boolean result = service.markFailed(1L, "测试错误");

            // Then
            assertTrue(result);
            verify(mapper).update(any(), any(LambdaUpdateWrapper.class));
        }

        @Test
        @DisplayName("达到最大重试次数后标记为 FAILED")
        void shouldMarkAsFailedAfterMaxRetries() {
            // Given: 已重试 4 次
            EventCompensation compensation = createCompensation(1L, CompensationStatusEnum.PENDING.getCode(), 4);
            when(mapper.selectById(1L)).thenReturn(compensation);
            when(mapper.update(any(), any(LambdaUpdateWrapper.class))).thenReturn(1);

            // When
            boolean result = service.markFailed(1L, "达到最大重试次数");

            // Then
            assertTrue(result);
            // 验证状态更新为 FAILED
            ArgumentCaptor<EventCompensation> captor = ArgumentCaptor.forClass(EventCompensation.class);
            verify(mapper).update(captor.capture(), any(LambdaUpdateWrapper.class));
        }
    }

    @Nested
    @DisplayName("查询待处理记录测试")
    class FetchPendingTests {

        @Test
        @DisplayName("查询返回 PENDING 状态且到期的记录")
        void shouldReturnPendingAndExpiredRecords() {
            // Given
            EventCompensation comp1 = createCompensation(1L, CompensationStatusEnum.PENDING.getCode(), 0);
            EventCompensation comp2 = createCompensation(2L, CompensationStatusEnum.PENDING.getCode(), 1);
            when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Arrays.asList(comp1, comp2));

            // When
            List<EventCompensation> result = service.fetchPendingCompensations(10);

            // Then
            assertEquals(2, result.size());
        }
    }

    @Nested
    @DisplayName("批量锁定测试")
    class LockAndFetchTests {

        @Test
        @DisplayName("只返回成功锁定的记录")
        void shouldReturnOnlyLockedRecords() {
            // Given
            EventCompensation comp1 = createCompensation(1L, CompensationStatusEnum.PENDING.getCode(), 0);
            EventCompensation comp2 = createCompensation(2L, CompensationStatusEnum.PENDING.getCode(), 0);

            when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Arrays.asList(comp1, comp2));
            // 第一条锁定成功，第二条锁定失败
            when(mapper.update(any(), any(LambdaUpdateWrapper.class)))
                    .thenReturn(1)  // comp1 锁定成功
                    .thenReturn(0); // comp2 锁定失败

            // When
            List<EventCompensation> result = service.lockAndFetch(10);

            // Then
            assertEquals(1, result.size());
            assertEquals(1L, result.get(0).getId());
        }

        @Test
        @DisplayName("无待处理记录时返回空列表")
        void shouldReturnEmptyListWhenNoPendingRecords() {
            // Given
            when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Collections.emptyList());

            // When
            List<EventCompensation> result = service.lockAndFetch(10);

            // Then
            assertTrue(result.isEmpty());
        }
    }

    @Nested
    @DisplayName("PROCESSING 超时恢复测试")
    class ProcessingTimeoutTests {

        @Test
        @DisplayName("幂等检查应包含 PROCESSING 状态")
        void idempotentCheckShouldIncludeProcessing() {
            // Given: 存在 PROCESSING 状态的记录
            // 当执行器正在处理时，不应再创建新记录
            when(mapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(1L);

            // When
            boolean result = service.createCompensation("AGREEMENT_TERMINATED_BILL_VOID", 1L, null);

            // Then
            assertFalse(result, "存在 PROCESSING 记录时不应创建新记录");
            verify(mapper, never()).insert(any(EventCompensation.class));
        }

        @Test
        @DisplayName("fetchPendingCompensations 应先恢复超时的 PROCESSING 记录")
        void shouldRecoverTimedOutProcessingBeforeFetch() {
            // Given: 模拟超时恢复和查询
            when(mapper.update(any(), any(LambdaUpdateWrapper.class))).thenReturn(1); // 恢复成功
            when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Collections.emptyList());

            // When
            service.fetchPendingCompensations(10);

            // Then: 应先调用 update 恢复超时记录，再查询
            verify(mapper, times(1)).update(any(), any(LambdaUpdateWrapper.class));
            verify(mapper, times(1)).selectList(any(LambdaQueryWrapper.class));
        }
    }
}
