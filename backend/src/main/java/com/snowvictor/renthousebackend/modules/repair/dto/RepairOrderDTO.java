package com.snowvictor.renthousebackend.modules.repair.dto;

import lombok.Data;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

@Data
public class RepairOrderDTO {
    /**
     * 合同ID
     */
    @NotNull(message = "合同ID不能为空")
    private Long agreementId;
    /**
     * 报修标题
     */
    @NotBlank(message = "报修标题不能为空")
    private String title;

    /**
     * 报修类型: 1-水电 2-家电 3-家具 4-门窗 5-其他
     */
    @NotNull(message = "报修类型不能为空")
    private Byte type;

    /**
     * 报修描述
     */
    @NotBlank(message = "问题描述不能为空")
    private String content;

    /**
     * 故障图片(逗号分隔)
     */
    private String images;
    
    /**
     * 故障图片文件ID列表（用于提交后绑定 file_detail）
     */
    private List<String> imageFileIds;

    /**
     * 联系电话
     */
    @NotBlank(message = "联系电话不能为空")
    private String contactPhone;

    /**
     * 方便上门时间
     */
    @NotBlank(message = "上门时间不能为空")
    private String availableTime;
}
