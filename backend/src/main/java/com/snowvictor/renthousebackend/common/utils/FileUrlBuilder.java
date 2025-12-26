package com.snowvictor.renthousebackend.common.utils;

import cn.hutool.core.util.StrUtil;
import com.snowvictor.renthousebackend.common.config.FileDomainProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 文件URL构建工具
 * 根据存储平台动态拼接完整访问URL
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Slf4j
@Component
public class FileUrlBuilder {

    @Autowired
    private FileDomainProperties fileDomainProperties;

    /**
     * 构建完整访问URL
     *
     * @param relativePath 相对路径（如：upload/house/image/abc.jpg）
     * @param platform     存储平台（如：minio-1, aliyun-oss-1）
     * @return 完整URL
     */
    public String buildFullUrl(String relativePath, String platform) {
        if (StrUtil.isBlank(relativePath)) {
            return null;
        }

        // 如果已经是完整URL，直接返回
        if (relativePath.startsWith("http://") || relativePath.startsWith("https://")) {
            return relativePath;
        }

        // 获取平台对应的域名
        String domain = fileDomainProperties.getDomainByPlatform(platform);

        if (StrUtil.isBlank(domain)) {
            log.warn("未配置平台 {} 的域名，返回相对路径", platform);
            return relativePath;
        }

        // 确保域名以 / 结尾
        if (!domain.endsWith("/")) {
            domain = domain + "/";
        }

        // 确保相对路径不以 / 开头
        if (relativePath.startsWith("/")) {
            relativePath = relativePath.substring(1);
        }

        return domain + relativePath;
    }

    /**
     * 构建完整访问URL（使用默认MinIO平台）
     *
     * @param relativePath 相对路径
     * @return 完整URL
     */
    public String buildFullUrl(String relativePath) {
        return buildFullUrl(relativePath, "minio");
    }

    /**
     * 从完整URL中提取相对路径
     *
     * @param fullUrl 完整URL
     * @return 相对路径
     */
    public String extractRelativePath(String fullUrl) {
        if (StrUtil.isBlank(fullUrl)) {
            return null;
        }

        // 如果不是完整URL，直接返回
        if (!fullUrl.startsWith("http://") && !fullUrl.startsWith("https://")) {
            return fullUrl;
        }

        // 尝试匹配各个域名配置
        String minio = fileDomainProperties.getMinio();
        if (StrUtil.isNotBlank(minio) && fullUrl.startsWith(minio)) {
            return fullUrl.substring(minio.length());
        }

        String oss = fileDomainProperties.getOss();
        if (StrUtil.isNotBlank(oss) && fullUrl.startsWith(oss)) {
            return fullUrl.substring(oss.length());
        }

        String cos = fileDomainProperties.getCos();
        if (StrUtil.isNotBlank(cos) && fullUrl.startsWith(cos)) {
            return fullUrl.substring(cos.length());
        }

        // 自定义平台
        for (String domain : fileDomainProperties.getCustom().values()) {
            if (StrUtil.isNotBlank(domain) && fullUrl.startsWith(domain)) {
                return fullUrl.substring(domain.length());
            }
        }

        // 无法识别，返回原值
        log.warn("无法从完整URL中提取相对路径：{}", fullUrl);
        return fullUrl;
    }
}

