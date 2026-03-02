package com.snowvictor.renthousebackend.modules.ai.tools.result;

import com.snowvictor.renthousebackend.modules.house.vo.HousePageVO;

import java.math.BigDecimal;

/**
 * 房源搜索结果（精简版，减少 token 消耗）
 */
public record HouseSearchResult(
        Long houseId,
        String title,
        String district,
        String address,
        String roomType,
        BigDecimal monthlyRent,
        Integer viewCount
) {
    /**
     * 从 HousePageVO 转换
     */
    public static HouseSearchResult from(HousePageVO vo) {
        String roomType = (vo.getRoomNum() != null ? vo.getRoomNum() : 0) + "室"
                + (vo.getHallNum() != null ? vo.getHallNum() : 0) + "厅"
                + (vo.getToiletNum() != null ? vo.getToiletNum() : 0) + "卫";
        return new HouseSearchResult(
                vo.getId(),
                vo.getTitle(),
                vo.getDistrict(),
                vo.getAddress(),
                roomType,
                vo.getRent(),
                vo.getViewCount()
        );
    }
}
