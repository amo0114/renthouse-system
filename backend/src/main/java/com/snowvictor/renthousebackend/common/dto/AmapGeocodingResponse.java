package com.snowvictor.renthousebackend.common.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

/**
 * 高德地图地理编码 API 响应
 *
 * @author MoYuan
 */
@Data
public class AmapGeocodingResponse {

    /**
     * 返回状态: 1-成功, 0-失败
     */
    private String status;

    /**
     * 返回的状态信息
     */
    private String info;

    /**
     * 状态码
     */
    @JsonProperty("infocode")
    private String infoCode;

    /**
     * 返回结果数目
     */
    private String count;

    /**
     * 地理编码信息列表
     */
    @JsonProperty("geocodes")
    private List<Geocode> geocodes;

    @Data
    public static class Geocode {
        /**
         * 格式化后的地址
         */
        @JsonProperty("formatted_address")
        private String formattedAddress;

        /**
         * 省份
         */
        private String province;

        /**
         * 城市
         */
        private String city;

        /**
         * 城市编码
         */
        @JsonProperty("citycode")
        private String cityCode;

        /**
         * 区/县
         */
        private String district;

        /**
         * 行政区编码
         */
        @JsonProperty("adcode")
        private String adCode;

        /**
         * 坐标点（经度,纬度）
         */
        private String location;

        /**
         * 匹配级别
         */
        private String level;
    }
}
