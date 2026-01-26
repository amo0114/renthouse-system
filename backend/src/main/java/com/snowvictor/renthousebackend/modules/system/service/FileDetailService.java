package com.snowvictor.renthousebackend.modules.system.service;

import com.snowvictor.renthousebackend.modules.system.entity.FileDetail;
import com.baomidou.mybatisplus.extension.service.IService;
import org.dromara.x.file.storage.core.FileInfo;

/**
 * <p>
 * 文件记录表 服务类
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
public interface FileDetailService  extends IService<FileDetail> {
    /**
     * 根据业务 ID 获取文件信息
     */
    public FileInfo getFileInfoByBusiness(String objectId, String objectType);

    /**
     * 根据 URL 获取文件详情
     */
    FileDetail getFileDetailByUrl(String url);
}
