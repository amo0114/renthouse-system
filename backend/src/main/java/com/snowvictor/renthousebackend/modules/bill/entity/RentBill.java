package com.snowvictor.renthousebackend.modules.bill.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.snowvictor.renthousebackend.common.entity.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;

import com.snowvictor.renthousebackend.modules.bill.enums.BillStatusEnum;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * <p>
 * 租金账单表
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Getter
@Setter
@ToString
@TableName("rent_bill")
@Accessors(chain = true)
public class RentBill extends BaseEntity {

    private static final long serialVersionUID = 1L;


    /**
     * 账单编号
     */
    @TableField("bill_no")
    private String billNo;

    /**
     * 合同ID
     */
    @TableField("agreement_id")
    private Long agreementId;

    /**
     * 房源ID
     */
    @TableField("house_id")
    private Long houseId;

    /**
     * 租客ID
     */
    @TableField("tenant_id")
    private Long tenantId;

    /**
     * 房东ID
     */
    @TableField("landlord_id")
    private Long landlordId;

    /**
     * 账单月份: 2025-01
     */
    @TableField("bill_month")
    private String billMonth;

    /**
     * 账单类型: 1-月租 2-押金 3-水电费 4-其他
     */
    @TableField("bill_type")
    private Byte billType;

    /**
     * 租金金额
     */
    @TableField("rent_amount")
    private BigDecimal rentAmount;

    /**
     * 水费
     */
    @TableField("water_fee")
    private BigDecimal waterFee;

    /**
     * 电费
     */
    @TableField("electric_fee")
    private BigDecimal electricFee;

    /**
     * 燃气费
     */
    @TableField("gas_fee")
    private BigDecimal gasFee;

    /**
     * 物业费
     */
    @TableField("property_fee")
    private BigDecimal propertyFee;

    /**
     * 其他费用
     */
    @TableField("other_fee")
    private BigDecimal otherFee;

    /**
     * 其他费用说明
     */
    @TableField("other_remark")
    private String otherRemark;

    /**
     * 应付总金额
     */
    @TableField("total_amount")
    private BigDecimal totalAmount;

    /**
     * 已付金额
     */
    @TableField("paid_amount")
    private BigDecimal paidAmount;

    /**
     * 应付日期
     */
    @TableField("due_date")
    private LocalDate dueDate;

    /**
     * 实际支付时间
     */
    @TableField("pay_time")
    private LocalDateTime payTime;

    /**
     * 状态: 0-待支付 1-已支付 2-已逾期 3-已作废
     */
    @TableField("status")
    private BillStatusEnum status;

    /**
     * 备注
     */
    @TableField("remark")
    private String remark;

    /**
     * 业务关联ID（如报修工单ID）
     * 用于维修账单等需要多次生成的场景，避免唯一键冲突
     */
    @TableField("biz_id")
    private Long bizId;
}
