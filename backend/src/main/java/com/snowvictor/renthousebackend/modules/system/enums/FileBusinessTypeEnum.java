package com.snowvictor.renthousebackend.modules.system.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * <p>
 * 文件业务类型枚举
 * 定义各种文件上传的业务场景
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Getter
@AllArgsConstructor
public enum FileBusinessTypeEnum {

    /**
     * 用户相关
     */
    USER_AVATAR("user/avatar", "用户头像", true, 5 * 1024 * 1024, "image/jpeg,image/png,image/gif"),
    USER_ID_CARD("user/id-card", "身份证照片", false, 10 * 1024 * 1024, "image/jpeg,image/png"),

    /**
     * 房源相关
     */
    HOUSE_IMAGE("house/image", "房源图片", true, 10 * 1024 * 1024, "image/jpeg,image/png,image/webp"),
    HOUSE_FLOOR_PLAN("house/floor-plan", "户型图", true, 5 * 1024 * 1024, "image/jpeg,image/png"),
    HOUSE_VIDEO("house/video", "房源视频", false, 100 * 1024 * 1024, "video/mp4,video/avi"),

    /**
     * 合同相关
     */
    AGREEMENT_FILE("agreement/file", "合同文件", false, 20 * 1024 * 1024, "application/pdf,image/jpeg,image/png"),
    AGREEMENT_SIGN("agreement/sign", "签名图片", true, 2 * 1024 * 1024, "image/png"),

    /**
     * 报修相关
     */
    REPAIR_IMAGE("repair/image", "报修图片", true, 10 * 1024 * 1024, "image/jpeg,image/png"),

    /**
     * 账单相关
     */
    BILL_RECEIPT("bill/receipt", "支付凭证", true, 10 * 1024 * 1024, "image/jpeg,image/png,application/pdf"),

    /**
     * 系统相关
     */
    SYSTEM_NOTICE("system/notice", "系统公告图片", true, 5 * 1024 * 1024, "image/jpeg,image/png"),
    COMMON_FILE("common/file", "通用文件", false, 50 * 1024 * 1024, null);

    /**
     * 存储路径前缀
     */
    private final String pathPrefix;

    /**
     * 业务描述
     */
    private final String description;

    /**
     * 是否生成缩略图
     */
    private final boolean generateThumbnail;

    /**
     * 文件大小限制（字节）
     */
    private final long maxSize;

    /**
     * 允许的文件类型（MIME类型，逗号分隔）
     */
    private final String allowedTypes;

    /**
     * 根据路径前缀获取枚举
     */
    public static FileBusinessTypeEnum fromPathPrefix(String pathPrefix) {
        for (FileBusinessTypeEnum type : values()) {
            if (type.pathPrefix.equals(pathPrefix)) {
                return type;
            }
        }
        return COMMON_FILE;
    }

    /**
     * 验证文件类型是否允许
     */
    public boolean isTypeAllowed(String contentType) {
        if (allowedTypes == null || allowedTypes.isEmpty()) {
            return true;
        }
        return allowedTypes.contains(contentType);
    }

    /**
     * 验证文件大小是否符合要求
     */
    public boolean isSizeAllowed(long fileSize) {
        return fileSize <= maxSize;
    }
}

