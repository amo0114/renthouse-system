package com.snowvictor.renthousebackend.modules.system.dto;

import com.snowvictor.renthousebackend.modules.system.enums.FileBusinessTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * <p>
 * 文件上传请求DTO
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Data
@Schema(description = "文件上传请求")
public class FileUploadDTO {

    @Schema(description = "业务类型", example = "HOUSE_IMAGE", required = true)
    private FileBusinessTypeEnum businessType;

    @Schema(description = "业务对象ID（如：房源ID、用户ID）", example = "123456")
    private String objectId;

    @Schema(description = "业务对象类型（如：house, user）", example = "house")
    private String objectType;

    @Schema(description = "自定义文件名（可选）")
    private String customFilename;

    @Schema(description = "额外属性（可选，JSON格式）")
    private String extraAttributes;
}

