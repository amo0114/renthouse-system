package com.snowvictor.renthousebackend.modules.repair.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.snowvictor.renthousebackend.common.entity.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;

import com.snowvictor.renthousebackend.modules.repair.enums.RepairStatusEnum;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * <p>
 * 报修工单表
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Getter
@Setter
@ToString
@Accessors(chain = true)
@TableName("repair_order")
public class RepairOrder extends BaseEntity {

    private static final long serialVersionUID = 1L;


    /**
     * 工单编号
     */
    @TableField("order_no")
    private String orderNo;

    /**
     * 房源ID
     */
    @TableField("house_id")
    private Long houseId;

    /**
     * 合同ID
     */
    @TableField("agreement_id")
    private Long agreementId;

    /**
     * 报修人ID
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 房东ID
     */
    @TableField("landlord_id")
    private Long landlordId;

    /**
     * 报修标题
     */
    @TableField("title")
    private String title;

    /**
     * 报修类型: 1-水电 2-家电 3-家具 4-门窗 5-其他
     */
    @TableField("type")
    private Byte type;

    /**
     * 报修描述
     */
    @TableField("content")
    private String content;

    /**
     * 故障图片(逗号分隔)
     */
    @TableField("images")
    private String images;

    /**
     * 联系电话
     */
    @TableField("contact_phone")
    private String contactPhone;

    /**
     * 方便上门时间
     */
    @TableField("available_time")
    private String availableTime;

    /**
     * 状态: 0-待处理 1-处理中 2-已完成 3-已取消 4-已拒绝
     */
    @TableField("status")
    private RepairStatusEnum status;

    /**
     * 处理备注
     */
    @TableField("handle_remark")
    private String handleRemark;

    /**
     * 处理时间
     */
    @TableField("handle_time")
    private LocalDateTime handleTime;

    /**
     * 完成时间
     */
    @TableField("complete_time")
    private LocalDateTime completeTime;

    /**
     * 维修费用
     */
    @TableField("cost")
    private BigDecimal cost;

    /**
     * 费用承担: 1-房东 2-租客 3-共同
     */
    @TableField("cost_bearer")
    private Byte costBearer;

    /**
     * 服务评分
     */
    @TableField("score")
    private Byte score;
}
