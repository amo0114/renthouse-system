package com.snowvictor.renthousebackend.modules.admin.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 后台首页 - 近7天趋势数据（折线图用）
 */
@Data
@Schema(description = "近7天新增趋势数据（用户/房源/合同）")
public class DashboardTrendVO {

    @Schema(description = "日期列表（格式：yyyy-MM-dd）", example = "[\"2023-10-01\", \"2023-10-02\"]")
    private List<String> dates;

    @Schema(description = "每日新增用户数，与 dates 长度一致", example = "[1, 2, 5, 3]")
    private List<Integer> users;

    @Schema(description = "每日新增房源数，与 dates 长度一致", example = "[0, 1, 0, 2]")
    private List<Integer> houses;

    @Schema(description = "每日新签合同数，与 dates 长度一致", example = "[0, 0, 1, 0]")
    private List<Integer> agreements;
}