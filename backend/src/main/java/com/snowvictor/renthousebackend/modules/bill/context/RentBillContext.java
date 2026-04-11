package com.snowvictor.renthousebackend.modules.bill.context;

import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 租金账单创建上下文
 *
 * <p>用于在事件中传递创建租金账单所需的完整数据，避免监听器回查数据库。
 *
 * @author MoYuan
 * @since 2026-03-28
 */
@Getter
public class RentBillContext {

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
     * 月租金
     */
    private final BigDecimal rentMoney;

    /**
     * 合同开始日期（首次租金应付日期）
     */
    private final LocalDate startDate;

    /**
     * 付款方式（如 y1f3 表示押一付三）
     */
    private final String payMethod;

    public RentBillContext(Long agreementId, Long houseId, Long tenantId,
                           Long landlordId, BigDecimal rentMoney, LocalDate startDate, String payMethod) {
        this.agreementId = agreementId;
        this.houseId = houseId;
        this.tenantId = tenantId;
        this.landlordId = landlordId;
        this.rentMoney = rentMoney;
        this.startDate = startDate;
        this.payMethod = payMethod;
    }
}
