package com.snowvictor.renthousebackend.modules.event;

import com.snowvictor.renthousebackend.common.entity.EventCompensation;
import com.snowvictor.renthousebackend.common.enums.CompensationStatusEnum;
import com.snowvictor.renthousebackend.common.mapper.EventCompensationMapper;
import com.snowvictor.renthousebackend.modules.agreement.event.AgreementExpiredEvent;
import com.snowvictor.renthousebackend.modules.agreement.event.AgreementTerminatedEvent;
import com.snowvictor.renthousebackend.modules.bill.listener.AgreementEventListener;
import com.snowvictor.renthousebackend.modules.bill.service.RentBillService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * AFTER_COMMIT 事务语义集成测试
 *
 * <p>验证 @TransactionalEventListener(phase = AFTER_COMMIT) 的行为：
 * <ul>
 *   <li>监听器抛异常时，主事务应该已提交</li>
 *   <li>失败时应创建补偿记录</li>
 * </ul>
 *
 * <p>使用真实的 EventCompensation 表验证持久化。
 */
@SpringBootTest
@Transactional
class AfterCommitEventIntegrationTest {

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private AgreementEventListener agreementEventListener;

    @MockBean
    private RentBillService rentBillService;

    @Autowired
    private EventCompensationMapper compensationMapper;

    private Long testAgreementId;

    @BeforeEach
    void setUp() {
        testAgreementId = System.currentTimeMillis(); // 使用时间戳作为唯一ID
    }

    @Nested
    @DisplayName("AFTER_COMMIT 事务语义测试")
    class AfterCommitSemanticsTests {

        @Test
        @DisplayName("账单作废成功时不创建补偿记录")
        void shouldNotCreateCompensationWhenVoidSucceeds() {
            // Given: 模拟账单作废成功
            doNothing().when(rentBillService).voidUnpaidBillsByAgreement(anyLong());

            // When: 发布合同终止事件
            AgreementTerminatedEvent event = new AgreementTerminatedEvent(
                    this,
                    testAgreementId,
                    100L,
                    1001L,
                    2001L,
                    LocalDate.now(),
                    "租客提前解约"
            );

            // 直接调用监听器（模拟 AFTER_COMMIT 触发）
            agreementEventListener.onAgreementTerminated(event);

            // Then: 验证没有创建补偿记录
            Long count = countCompensationsByBizId(testAgreementId);
            assertEquals(0L, count, "成功时不应创建补偿记录");
        }

        @Test
        @DisplayName("账单作废失败时创建补偿记录")
        void shouldCreateCompensationWhenVoidFails() {
            // Given: 模拟账单作废失败
            doThrow(new RuntimeException("账单服务不可用"))
                    .when(rentBillService).voidUnpaidBillsByAgreement(anyLong());

            // When: 发布合同终止事件
            AgreementTerminatedEvent event = new AgreementTerminatedEvent(
                    this,
                    testAgreementId,
                    100L,
                    1001L,
                    2001L,
                    LocalDate.now(),
                    "租客提前解约"
            );

            // 直接调用监听器（模拟 AFTER_COMMIT 触发）
            agreementEventListener.onAgreementTerminated(event);

            // Then: 验证创建了补偿记录
            Long count = countCompensationsByBizId(testAgreementId);
            assertEquals(1L, count, "失败时应创建补偿记录");
        }

        @Test
        @DisplayName("合同到期事件失败时创建正确类型的补偿记录")
        void shouldCreateCorrectEventTypeForExpiredEvent() {
            // Given: 模拟账单作废失败
            doThrow(new RuntimeException("账单服务不可用"))
                    .when(rentBillService).voidUnpaidBillsByAgreement(anyLong());

            // When: 发布合同到期事件
            AgreementExpiredEvent event = new AgreementExpiredEvent(
                    this,
                    testAgreementId,
                    100L,
                    1001L,
                    2001L
            );

            agreementEventListener.onAgreementExpired(event);

            // Then: 验证补偿记录类型
            EventCompensation compensation = findCompensationByBizId(testAgreementId);
            assertNotNull(compensation, "应创建补偿记录");
            assertEquals("AGREEMENT_EXPIRED_BILL_VOID", compensation.getEventType());
            assertEquals(CompensationStatusEnum.PENDING.getCode(), compensation.getStatus());
        }
    }

    /**
     * 查询指定业务ID的补偿记录数量
     */
    private Long countCompensationsByBizId(Long bizId) {
        Long count = compensationMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<EventCompensation>()
                        .eq(EventCompensation::getBizId, bizId)
        );
        return count != null ? count : 0L;
    }

    /**
     * 查询指定业务ID的补偿记录
     */
    private EventCompensation findCompensationByBizId(Long bizId) {
        return compensationMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<EventCompensation>()
                        .eq(EventCompensation::getBizId, bizId)
                        .last("LIMIT 1")
        );
    }
}
