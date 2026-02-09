package com.snowvictor.renthousebackend.modules.agreement.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.snowvictor.renthousebackend.common.entity.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;

import com.snowvictor.renthousebackend.modules.agreement.enums.AgreementStatusEnum;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * <p>
 * 租赁合同表
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Getter
@Setter
@ToString
@TableName("agreement")
@Accessors(chain = true)
public class Agreement extends BaseEntity {

    private static final long serialVersionUID = 1L;


    /**
     * 合同编号
     */
    @TableField("contract_no")
    private String contractNo;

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
     * 租期开始日期
     */
    @TableField("start_date")
    private LocalDate startDate;

    /**
     * 租期结束日期
     */
    @TableField("end_date")
    private LocalDate endDate;

    /**
     * 月租金
     */
    @TableField("rent_money")
    private BigDecimal rentMoney;

    /**
     * 押金金额
     */
    @TableField("deposit_money")
    private BigDecimal depositMoney;

    /**
     * 付款方式
     */
    @TableField("pay_method")
    private String payMethod;

    /**
     * 每月付款日
     */
    @TableField("pay_day")
    private Integer payDay;

    /**
     * 合同内容(HTML)
     */
    @TableField("content")
    private String content;

    /**
     * 租客签名图片
     */
    @TableField("tenant_sign")
    private String tenantSign;

    /**
     * 租客签名时间
     */
    @TableField("tenant_sign_time")
    private LocalDateTime tenantSignTime;

    /**
     * 房东签名图片
     */
    @TableField("landlord_sign")
    private String landlordSign;

    /**
     * 房东签名时间
     */
    @TableField("landlord_sign_time")
    private LocalDateTime landlordSignTime;

    /**
     * 签署截止时间(超时自动作废)
     */
    @TableField("sign_deadline")
    private LocalDateTime signDeadline;

    /**
     * 状态: 0-待签署 1-待房东签 2-待租客签 3-已生效 4-已到期 5-已解约 6-已作废
     */
    @TableField("status")
    private AgreementStatusEnum status;

    /**
     * 合同生效时间
     */
    @TableField("effective_time")
    private LocalDateTime effectiveTime;

    /**
     * 解约原因
     */
    @TableField("terminate_reason")
    private String terminateReason;

    /**
     * 解约时间
     */
    @TableField("terminate_time")
    private LocalDateTime terminateTime;
}
