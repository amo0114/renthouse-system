package com.snowvictor.renthousebackend.modules.map.service;

import com.snowvictor.renthousebackend.modules.map.vo.MapDistrictNodeVO;
import com.snowvictor.renthousebackend.modules.map.vo.MapGeocodeVO;
import com.snowvictor.renthousebackend.modules.map.vo.MapRegeoVO;
import com.snowvictor.renthousebackend.modules.map.vo.MapTipVO;

import java.math.BigDecimal;
import java.util.List;

public interface MapService {

    /**
     * 查询行政区树
     */
    MapDistrictNodeVO getDistrictTree(String keywords, Integer subdistrict);

    /**
     * 输入提示
     */
    List<MapTipVO> getInputTips(String keywords, String city, Boolean cityLimit);

    /**
     * 逆地理编码（经纬度转地址）
     */
    MapRegeoVO reverseGeocode(BigDecimal lng, BigDecimal lat);

    /**
     * 地理编码（地址转经纬度和 adcode）
     * @param address 地址字符串
     * @return 地理编码结果
     */
    MapGeocodeVO geocode(String address);
}
