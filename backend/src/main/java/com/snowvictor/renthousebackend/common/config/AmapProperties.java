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

     * 高德地图 Web 服务安全密钥（用于 sig 数字签名）
     * 配置后将自动附加 sig 参数
     * 高德地图安全密钥（可选）
     * <p>
     * 用于生成 sig 签名；未配置时不参与签名。
     * 对应配置项：amap.api.private-key
     * </p>

     */
    private String privateKey;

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
