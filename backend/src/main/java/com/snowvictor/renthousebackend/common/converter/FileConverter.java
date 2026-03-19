package com.snowvictor.renthousebackend.common.converter;

import cn.hutool.core.lang.Dict;
import com.snowvictor.renthousebackend.modules.system.entity.FileDetail;
import org.dromara.x.file_storage.core.FileInfo;

/**
 * 文件信息转换器
 * 用于 FileDetail (数据库实体) 与 FileInfo (x-file-storage 框架对象) 之间的转换
 *
 * 替代 BeanUtil.copyProperties，提供类型安全的转换方法
 */
public final class FileConverter {

    private FileConverter() {
        // 私有构造函数，防止实例化
    }

    /**
     * FileDetail 转 FileInfo
     *
     * @param detail 数据库实体
     * @return FileInfo 对象，如果 detail 为 null 则返回 null
     */
    public static FileInfo toFileInfo(FileDetail detail) {
        if (detail == null) {
            return null;
        }

        FileInfo info = new FileInfo();
        info.setId(detail.getId());
        info.setUrl(detail.getUrl());
        info.setSize(detail.getSize());
        info.setFilename(detail.getFilename());
        info.setOriginalFilename(detail.getOriginalFilename());
        info.setBasePath(detail.getBasePath());
        info.setPath(detail.getPath());
        info.setExt(detail.getExt());
        info.setContentType(detail.getContentType());
        info.setPlatform(detail.getPlatform());
        info.setThUrl(detail.getThUrl());
        info.setThFilename(detail.getThFilename());
        info.setThSize(detail.getThSize());
        info.setThContentType(detail.getThContentType());

        // 处理附加属性：将 objectId 和 objectType 放入 attr
        // FileInfo.setAttr 接受 cn.hutool.core.lang.Dict 类型
        if (detail.getObjectId() != null || detail.getObjectType() != null) {
            Dict attr = Dict.create();
            if (detail.getObjectId() != null) {
                attr.set("objectId", detail.getObjectId());
            }
            if (detail.getObjectType() != null) {
                attr.set("objectType", detail.getObjectType());
            }
            info.setAttr(attr);
        }

        return info;
    }

    /**
     * FileInfo 转 FileDetail
     *
     * @param info x-file-storage 框架对象
     * @return FileDetail 实体，如果 info 为 null 则返回 null
     */
    public static FileDetail toFileDetail(FileInfo info) {
        if (info == null) {
            return null;
        }

        FileDetail detail = new FileDetail();
        detail.setId(info.getId());
        detail.setUrl(info.getUrl());
        detail.setSize(info.getSize());
        detail.setFilename(info.getFilename());
        detail.setOriginalFilename(info.getOriginalFilename());
        detail.setBasePath(info.getBasePath());
        detail.setPath(info.getPath());
        detail.setExt(info.getExt());
        detail.setContentType(info.getContentType());
        detail.setPlatform(info.getPlatform());
        detail.setThUrl(info.getThUrl());
        detail.setThFilename(info.getThFilename());
        detail.setThSize(info.getThSize());
        detail.setThContentType(info.getThContentType());

        // 处理附加属性：从 attr 中提取 objectId 和 objectType
        // FileInfo.getAttr 返回 cn.hutool.core.lang.Dict，继承自 HashMap
        Dict attr = info.getAttr();
        if (attr != null) {
            detail.setObjectId((String) attr.get("objectId"));
            detail.setObjectType((String) attr.get("objectType"));
        }

        return detail;
    }

    /**
     * 更新 FileDetail（从 FileInfo 复制属性到已存在的 FileDetail）
     * 用于更新操作
     *
     * @param info   源对象
     * @param detail 目标对象
     */
    public static void updateFromFileInfo(FileInfo info, FileDetail detail) {
        if (info == null || detail == null) {
            return;
        }

        detail.setId(info.getId());
        detail.setUrl(info.getUrl());
        detail.setSize(info.getSize());
        detail.setFilename(info.getFilename());
        detail.setOriginalFilename(info.getOriginalFilename());
        detail.setBasePath(info.getBasePath());
        detail.setPath(info.getPath());
        detail.setExt(info.getExt());
        detail.setContentType(info.getContentType());
        detail.setPlatform(info.getPlatform());
        detail.setThUrl(info.getThUrl());
        detail.setThFilename(info.getThFilename());
        detail.setThSize(info.getThSize());
        detail.setThContentType(info.getThContentType());

        Dict attr = info.getAttr();
        if (attr != null) {
            detail.setObjectId((String) attr.get("objectId"));
            detail.setObjectType((String) attr.get("objectType"));
        }
    }
}
