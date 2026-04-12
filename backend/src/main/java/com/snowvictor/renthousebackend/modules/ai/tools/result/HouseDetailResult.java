package com.snowvictor.renthousebackend.modules.ai.tools.result;

import com.snowvictor.renthousebackend.modules.house.vo.HouseDetailVO;

import java.math.BigDecimal;
import java.util.List;

/**
 * 房源详情结果（精简版）
 */
public record HouseDetailResult(
        Long houseId,
        String title,
        String fullAddress,
        String roomType,
        BigDecimal monthlyRent,
        BigDecimal deposit,
        String payMethod,
        BigDecimal area,
        String floor,
        String orientation,
        String decoration,
        String description,
        List<String> facilities,
        String landlordName,
        Integer viewCount
) {
    /**
     * 从 HouseDetailVO 转换
     */
    public static HouseDetailResult from(HouseDetailVO vo) {
        String fullAddress = (vo.getCity() != null ? vo.getCity() : "")
                + (vo.getDistrict() != null ? vo.getDistrict() : "")
                + (vo.getAddress() != null ? vo.getAddress() : "");
        String roomType = vo.getRoomTypeStr();
        String floor = vo.getFloorStr();
        String landlordName = vo.getLandlord() != null ? vo.getLandlord().getName() : null;

        return new HouseDetailResult(
                vo.getId(),
                vo.getTitle(),
                fullAddress,
                roomType,
                vo.getMonthlyRent(),
                vo.getDeposit(),
                vo.getPayMethodLabel(),
                vo.getArea(),
                floor,
                vo.getOrientationLabel(),
                vo.getDecorationLabel(),
                vo.getDescription(),
                vo.getFacilities(),
                landlordName,
                vo.getViewCount()
        );
    }
}
