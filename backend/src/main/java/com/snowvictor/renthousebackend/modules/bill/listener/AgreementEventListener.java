package com.snowvictor.renthousebackend.modules.bill.listener;

import cn.hutool.core.date.DatePattern;
import com.snowvictor.renthousebackend.common.compensation.EventCompensationService;
import com.snowvictor.renthousebackend.modules.agreement.event.AgreementExpiredEvent;
import com.snowvictor.renthousebackend.modules.agreement.event.AgreementSignedEvent;
import com.snowvictor.renthousebackend.modules.agreement.event.AgreementTerminatedEvent;
import com.snowvictor.renthousebackend.modules.bill.context.DepositBillContext;
import com.snowvictor.renthousebackend.modules.bill.context.RentBillContext;
import com.snowvictor.renthousebackend.modules.bill.service.RentBillService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 合同事件监听器
 *
 * <p>监听合同相关事件，触发账单相关业务逻辑。
 *
 * <p>事件处理策略：
 * <ul>
 *   <li>合同签署事件（BEFORE_COMMIT）：账单创建失败时回滚整个事务，保证强一致性</li>
 *   <li>合同终止/到期事件（AFTER_COMMIT）：账单作废失败时记录补偿记录，允许最终一致性</li>
 * </ul>
 *
 * @author MoYuan
 * @since 2026-03-27
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AgreementEventListener {

    private static final String EVENT_TYPE_TERMINATED = "AGREEMENT_TERMINATED_BILL_VOID";
    private static final String EVENT_TYPE_EXPIRED = "AGREEMENT_EXPIRED_BILL_VOID";

    private final RentBillService rentBillService;
    private final EventCompensationService compensationService;

    /**
     * 监听合同签署完成事件，创建押金和租金账单
     *
     * <p>使用 BEFORE_COMMIT 阶段执行，确保账单创建失败时事务回滚。
     * 如果账单创建失败，合同签署也会回滚，保持数据一致性。
     *
     * <p>优化：使用事件携带的上下文数据，避免回查数据库。
     *
     * @param event 合同签署事件
     */
    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onAgreementSigned(AgreementSignedEvent event) {
        Long agreementId = event.getAgreementId();
        log.info("[AGREEMENT-SIGNED-EVENT] 开始创建账单: agreementId={}", agreementId);

        // 解析付款规则
        PayMethodRule payRule = parsePayMethodRule(event.getPayMethod());

        // 创建押金账单（使用事件上下文，无需回查数据库）
        BigDecimal depositMoney = event.getDepositMoney();
        if (depositMoney != null && depositMoney.compareTo(BigDecimal.ZERO) > 0) {
            DepositBillContext depositContext = new DepositBillContext(
                    agreementId,
                    event.getHouseId(),
                    event.getTenantId(),
                    event.getLandlordId(),
                    depositMoney,
                    event.getStartDate()
            );
            rentBillService.createDepositBill(depositContext);
            log.info("[AGREEMENT-SIGNED-EVENT] 押金账单创建成功: agreementId={}", agreementId);
        }

        // 创建租金账单（使用事件上下文，无需回查数据库）
        LocalDate startDate = event.getStartDate();
        String billMonth = startDate.format(DatePattern.NORM_MONTH_FORMATTER);
        RentBillContext rentBillContext = new RentBillContext(
                agreementId,
                event.getHouseId(),
                event.getTenantId(),
                event.getLandlordId(),
                event.getRentMoney(),
                startDate,
                event.getPayMethod()
        );
        rentBillService.createRentBill(rentBillContext, billMonth, payRule.payMonths);
        log.info("[AGREEMENT-SIGNED-EVENT] 租金账单创建成功: agreementId={}, billMonth={}", agreementId, billMonth);
    }

    /**
     * 解析付款方式
     *
     * <p>付款方式格式必须为 "y{押}f{付}"，如 "y1f3" 表示押一付三。
     * 非法格式会导致账单金额错误，因此必须严格校验。
     *
     * @param payMethod 付款方式字符串
     * @return 付款规则
     * @throws IllegalArgumentException 如果付款方式格式非法
     */
    private PayMethodRule parsePayMethodRule(String payMethod) {
        if (payMethod == null || payMethod.isBlank()) {
            log.error("[AGREEMENT-SIGNED-EVENT] 付款方式为空，无法创建账单");
            throw new IllegalArgumentException("付款方式不能为空");
        }
        Pattern pattern = Pattern.compile("^y(\\d+)f(\\d+)$", Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(payMethod.trim());
        if (!matcher.matches()) {
            log.error("[AGREEMENT-SIGNED-EVENT] 付款方式格式非法: {}", payMethod);
            throw new IllegalArgumentException("付款方式格式非法: " + payMethod);
        }
        int depositMonths = Integer.parseInt(matcher.group(1));
        int payMonths = Integer.parseInt(matcher.group(2));
        if (depositMonths < 1 || payMonths < 1) {
            log.error("[AGREEMENT-SIGNED-EVENT] 付款方式参数无效: depositMonths={}, payMonths={}", depositMonths, payMonths);
            throw new IllegalArgumentException("付款方式参数无效");
        }
        return new PayMethodRule(depositMonths, payMonths);
    }

    private static class PayMethodRule {
        private final int depositMonths;
        private final int payMonths;

        private PayMethodRule(int depositMonths, int payMonths) {
            this.depositMonths = depositMonths;
            this.payMonths = payMonths;
        }
    }

    /**
     * 监听合同终止/解约事件，作废未支付账单
     *
     * <p>使用 AFTER_COMMIT 阶段执行，允许最终一致性：
     * <ul>
     *   <li>账单作废失败不影响合同解约的成功</li>
     *   <li>解约是业务关键操作，不应被账单服务阻塞</li>
     *   <li>失败时记录补偿记录，由定时任务自动重试</li>
     * </ul>
     *
     * @param event 合同终止事件
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAgreementTerminated(AgreementTerminatedEvent event) {
        Long agreementId = event.getAgreementId();
        log.info("[AGREEMENT-TERMINATED-EVENT] 开始作废未支付账单: agreementId={}, reason={}",
                agreementId, event.getTerminateReason());

        try {
            rentBillService.voidUnpaidBillsByAgreement(agreementId);
            log.info("[AGREEMENT-TERMINATED-EVENT] 未支付账单作废成功: agreementId={}", agreementId);
        } catch (Exception e) {
            // 记录补偿记录，由定时任务自动重试
            log.error("[AGREEMENT-TERMINATED-EVENT] 作废未支付账单失败，创建补偿记录: agreementId={}",
                    agreementId, e);

            Map<String, Object> payload = new HashMap<>();
            payload.put("agreementId", agreementId);
            payload.put("houseId", event.getHouseId());
            payload.put("tenantId", event.getTenantId());
            payload.put("landlordId", event.getLandlordId());
            payload.put("terminateReason", event.getTerminateReason());

            compensationService.createCompensation(EVENT_TYPE_TERMINATED, agreementId, payload);
        }
    }

    /**
     * 监听合同到期事件，作废未支付账单
     *
     * <p>使用 AFTER_COMMIT 阶段执行，允许最终一致性：
     * <ul>
     *   <li>账单作废失败不影响合同到期处理的成功</li>
     *   <li>到期是定时任务触发的关键操作，不应被账单服务阻塞</li>
     *   <li>失败时记录补偿记录，由定时任务自动重试</li>
     * </ul>
     *
     * @param event 合同到期事件
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAgreementExpired(AgreementExpiredEvent event) {
        Long agreementId = event.getAgreementId();
        log.info("[AGREEMENT-EXPIRED-EVENT] 开始作废未支付账单: agreementId={}", agreementId);

        try {
            rentBillService.voidUnpaidBillsByAgreement(agreementId);
            log.info("[AGREEMENT-EXPIRED-EVENT] 未支付账单作废成功: agreementId={}", agreementId);
        } catch (Exception e) {
            // 记录补偿记录，由定时任务自动重试
            log.error("[AGREEMENT-EXPIRED-EVENT] 作废未支付账单失败，创建补偿记录: agreementId={}",
                    agreementId, e);

            Map<String, Object> payload = new HashMap<>();
            payload.put("agreementId", agreementId);
            payload.put("houseId", event.getHouseId());
            payload.put("tenantId", event.getTenantId());
            payload.put("landlordId", event.getLandlordId());

            compensationService.createCompensation(EVENT_TYPE_EXPIRED, agreementId, payload);
        }
    }
}
