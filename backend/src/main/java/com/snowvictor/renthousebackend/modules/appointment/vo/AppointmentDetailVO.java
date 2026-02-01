package com.snowvictor.renthousebackend.modules.appointment.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Schema(description = "预约详情VO")
public class AppointmentDetailVO {

    @Schema(description = "预约ID")
    private Long id;

    @Schema(description = "预约人ID")
    private Long userId;
    @Schema(description = "预约编号")
    private String appointNo;

    @Schema(description = "房东ID")
    private Long landlordId;

    @Schema(description = "状态: 0-待确认 1-已确认 2-已取消 3-已完成 4-已爽约")
    private Integer status;

    @Schema(description = "房源ID")
    private Long houseId;

    @Schema(description = "房源封面图")
    private String houseImage;

    @Schema(description = "房源标题")
    private String houseTitle;

    @Schema(description = "房源地址")
    private String houseAddress;

    @Schema(description = "房源租金")
    private BigDecimal housePrice;

    @Schema(description = "预约日期")
    private String appointDate;

    @Schema(description = "预约开始时间")
    private String appointStart;

    @Schema(description = "预约结束时间")
    private String appointEnd;

    @Schema(description = "预约时段文本")
    private String appointTime;

    @Schema(description = "时间段文案")
    private String timeSlotText;

    @Schema(description = "联系人姓名")
    private String contactName;

    @Schema(description = "联系人电话")
    private String contactPhone;

    @Schema(description = "留言备注")
    private String message;

    @Schema(description = "取消原因")
    private String cancelReason;

    @Schema(description = "取消方: 1-租客 2-房东")
    private Byte cancelBy;

    @Schema(description = "预约创建时间")
    private LocalDateTime createTime;

    @Schema(description = "完成时间")
    private LocalDateTime completeTime;
}
