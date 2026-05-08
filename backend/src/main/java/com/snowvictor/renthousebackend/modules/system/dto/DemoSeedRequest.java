package com.snowvictor.renthousebackend.modules.system.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 演示数据 seed 请求
 *
 * @author MoYuan
 */
@Data
@Schema(description = "演示数据 seed 请求")
public class DemoSeedRequest {

    @Schema(description = "上传到 MinIO 的图片清单（房源图片池，至少 4 张）")
    private List<UploadedImage> imageUrls;

    @Schema(description = "本次生成的房源数量，1-10。默认 1（用于首次验证），验证通过后再传 10",
            defaultValue = "1", example = "1")
    private Integer houseCount = 1;

    @Schema(description = "是否同时生成关联数据（预约/合同/账单/聊天）。"
            + "houseCount<3 时建议 false 否则索引超界",
            defaultValue = "false")
    private Boolean withRelations = false;

    @Data
    @Schema(description = "已上传图片")
    public static class UploadedImage {

        @Schema(description = "MinIO 相对路径，写入 house.cover_url / house_image.img_url")
        private String url;

        @Schema(description = "MinIO 文件 ID，写入 house_image.file_id")
        private String fileId;

        @Schema(description = "完整访问 URL，仅前端预览用")
        private String fullUrl;
    }
}
