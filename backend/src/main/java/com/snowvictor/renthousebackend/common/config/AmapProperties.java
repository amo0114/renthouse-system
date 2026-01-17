package com.snowvictor.renthousebackend.common.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 高德地图 API 配置
 *
 * @author MoYuan
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "amap.api")
public class AmapProperties {

    /**
     * 高德地图 API Key
     */
    private String key;

    /**
     * 地理编码 API URL
     */
    private String geocodingUrl;

    /**
     * 请求超时时间（毫秒）
     */
    private Integer timeout = 5000;

    /**
     * 重试次数
     */
    private Integer retryTimes = 2;
}
