package com.snowvictor.renthousebackend.modules.bill.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.snowvictor.renthousebackend.common.entity.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * <p>
 * 支付记录表
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Getter
@Setter
@ToString
@Accessors(chain = true)
@TableName("payment_record")
public class PaymentRecord extends BaseEntity {

    private static final long serialVersionUID = 1L;


    /**
     * 支付流水号
     */
    @TableField("pay_no")
    private String payNo;

    /**
     * 账单ID
     */
    @TableField("bill_id")
    private Long billId;

    /**
     * 合同ID
     */
    @TableField("agreement_id")
    private Long agreementId;

    /**
     * 付款人ID
     */
    @TableField("payer_id")
    private Long payerId;

    /**
     * 收款人ID
     */
    @TableField("payee_id")
    private Long payeeId;

    /**
     * 支付金额
     */
    @TableField("pay_amount")
    private BigDecimal payAmount;

    /**
     * 支付方式: 1-支付宝 2-微信 3-银行卡 4-现金
     */
    @TableField("pay_type")
    private Byte payType;

    /**
     * 第三方交易号
     */
    @TableField("trade_no")
    private String tradeNo;

    /**
     * 状态: 0-待支付 1-已支付 2-已退款
     */
    @TableField("status")
    private Byte status;

    /**
     * 支付时间
     */
    @TableField("pay_time")
    private LocalDateTime payTime;

    /**
     * 备注
     */
    @TableField("remark")
    private String remark;
}
