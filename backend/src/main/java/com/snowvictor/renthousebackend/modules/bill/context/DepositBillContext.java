package com.snowvictor.renthousebackend.modules.bill.context;

import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 押金账单创建上下文
 *
 * <p>用于在事件中传递创建押金账单所需的完整数据，避免监听器回查数据库。
 *
 * @author MoYuan
 * @since 2026-03-28
 */
@Getter
public class DepositBillContext {

    /**
     * 合同ID
     */
    private final Long agreementId;

    /**
     * 房源ID
     */
    private final Long houseId;

    /**
     * 租客ID
     */
    private final Long tenantId;

    /**
     * 房东ID
     */
    private final Long landlordId;

    /**
     * 押金金额
     */
    private final BigDecimal depositMoney;

    /**
     * 合同开始日期（押金应付日期）
     */
    private final LocalDate startDate;

    public DepositBillContext(Long agreementId, Long houseId, Long tenantId,
                              Long landlordId, BigDecimal depositMoney, LocalDate startDate) {
        this.agreementId = agreementId;
        this.houseId = houseId;
        this.tenantId = tenantId;
        this.landlordId = landlordId;
        this.depositMoney = depositMoney;
        this.startDate = startDate;
    }
}
