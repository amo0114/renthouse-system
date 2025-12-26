package com.snowvictor.renthousebackend.common.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * <p>
 * 文件域名配置
 * 支持多存储平台的域名配置
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Data
@Component
@ConfigurationProperties(prefix = "file.domain")
public class FileDomainProperties {

    /**
     * MinIO 访问域名
     * 例：http://192.168.18.133:9000/rent-house/
     */
    private String minio;

    /**
     * 阿里云 OSS 访问域名（预留）
     * 例：https://rent-house.oss-cn-hangzhou.aliyuncs.com/
     */
    private String oss;

    /**
     * 腾讯云 COS 访问域名（预留）
     * 例：https://rent-house-1234567890.cos.ap-guangzhou.myqcloud.com/
     */
    private String cos;

    /**
     * 本地静态资源访问域名（预留）
     * 例：http://localhost:8080/static/
     */
    private String local;

    /**
     * CDN 域名（预留）
     * 例：https://cdn.rent-house.com/
     */
    private String cdn;

    /**
     * 自定义平台域名映射
     * key: 平台标识（如 minio-1, oss-1）
     * value: 访问域名
     */
    private Map<String, String> custom = new HashMap<>();

    /**
     * 根据平台名称获取域名
     * 支持：minio-1 → minio, aliyun-oss-1 → oss
     */
    public String getDomainByPlatform(String platform) {
        if (platform == null || platform.isEmpty()) {
            return minio; // 默认使用 MinIO
        }

        // 1. 先查找自定义配置
        String customDomain = custom.get(platform);
        if (customDomain != null) {
            return customDomain;
        }

        // 2. 根据平台标识匹配预定义域名
        String platformLower = platform.toLowerCase();

        if (platformLower.contains("minio")) {
            return minio;
        } else if (platformLower.contains("oss") || platformLower.contains("aliyun")) {
            return oss != null ? oss : minio;
        } else if (platformLower.contains("cos") || platformLower.contains("tencent")) {
            return cos != null ? cos : minio;
        } else if (platformLower.contains("local")) {
            return local != null ? local : minio;
        } else if (platformLower.contains("cdn")) {
            return cdn != null ? cdn : minio;
        }

        // 3. 默认返回 MinIO
        return minio;
    }
}

