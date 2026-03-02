package com.snowvictor.renthousebackend.modules.system.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * <p>
 * 文件业务类型信息VO
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "文件业务类型信息")
public class FileBusinessTypeVO {

    @Schema(description = "业务类型编码", example = "HOUSE_IMAGE")
    private String code;

    @Schema(description = "业务描述", example = "房源图片")
    private String description;

    @Schema(description = "存储路径前缀", example = "house/image")
    private String pathPrefix;

    @Schema(description = "是否生成缩略图")
    private boolean generateThumbnail;

    @Schema(description = "最大文件大小（字节）", example = "10485760")
    private long maxSize;

    @Schema(description = "最大文件大小（MB）", example = "10")
    private long maxSizeMB;

    @Schema(description = "允许的文件类型", example = "image/jpeg,image/png,image/webp")
    private String allowedTypes;
}

