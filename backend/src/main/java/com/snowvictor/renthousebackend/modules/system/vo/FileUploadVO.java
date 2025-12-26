package com.snowvictor.renthousebackend.modules.system.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * <p>
 * 文件上传响应VO
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "文件上传响应")
public class FileUploadVO {

    @Schema(description = "文件ID")
    private String fileId;

    @Schema(description = "文件相对路径", example = "upload/house/image/abc.jpg")
    private String url;

    @Schema(description = "文件完整访问URL", example = "http://192.168.18.133:9000/rent-house/upload/house/image/abc.jpg")
    private String fullUrl;

    @Schema(description = "缩略图相对路径")
    private String thumbnailUrl;

    @Schema(description = "缩略图完整访问URL")
    private String thumbnailFullUrl;

    @Schema(description = "存储平台", example = "minio-1")
    private String platform;

    @Schema(description = "原始文件名")
    private String originalFilename;

    @Schema(description = "存储文件名")
    private String filename;

    @Schema(description = "文件大小（字节）")
    private Long size;

    @Schema(description = "文件扩展名")
    private String ext;

    @Schema(description = "MIME类型")
    private String contentType;

    @Schema(description = "业务类型")
    private String businessType;

    @Schema(description = "业务对象ID")
    private String objectId;

    @Schema(description = "业务对象类型")
    private String objectType;

    @Schema(description = "上传时间")
    private LocalDateTime createTime;
}

