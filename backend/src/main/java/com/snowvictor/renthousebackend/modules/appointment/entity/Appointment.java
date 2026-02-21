package com.snowvictor.renthousebackend.modules.appointment.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.snowvictor.renthousebackend.common.entity.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;

import com.snowvictor.renthousebackend.modules.appointment.enums.AppointmentStatusEnum;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * <p>
 * 预约看房表
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Getter
@Setter
@ToString
@Accessors(chain = true)
@TableName("appointment")
public class Appointment extends BaseEntity {

    private static final long serialVersionUID = 1L;


    /**
     * 预约编号
     */
    @TableField("appoint_no")
    private String appointNo;

    /**
     * 房源ID
     */
    @TableField("house_id")
    private Long houseId;

    /**
     * 预约人ID(租客)
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 房东ID
     */
    @TableField("landlord_id")
    private Long landlordId;

    /**
     * 预约日期
     */
    @TableField("appoint_date")
    private LocalDate appointDate;

    /**
     * 预约时间段
     */
    @TableField("appoint_time")
    private String appointTime;

    /**
     * 联系人姓名
     */
    @TableField("contact_name")
    private String contactName;

    /**
     * 联系电话
     */
    @TableField("contact_phone")
    private String contactPhone;

    /**
     * 留言备注
     */
    @TableField("message")
    private String message;

    /**
     * 状态: 0-待确认 1-已确认 2-已取消 3-已完成 4-已爽约
     */
    @TableField("status")
    private AppointmentStatusEnum status;

    /**
     * 取消原因
     */
    @TableField("cancel_reason")
    private String cancelReason;

    /**
     * 取消方: 1-租客 2-房东
     */
    @TableField("cancel_by")
    private Byte cancelBy;

    /**
     * 完成时间
     */
    @TableField("complete_time")
    private LocalDateTime completeTime;

    /**
     * 预约开始时间（精确到时分）
     */
    @TableField("appoint_start")
    private LocalDateTime appointStart;

    /**
     * 预约结束时间（精确到时分）
     */
    @TableField("appoint_end")
    private LocalDateTime appointEnd;

    /**
     * 时间段编码，如 AM_09_12 / PM_14_18
     */
    @TableField("time_slot_code")
    private String timeSlotCode;

    /**
     * 时间段文案，如 上午/下午（可选）
     */
    @TableField("time_slot_text")
    private String timeSlotText;

}
