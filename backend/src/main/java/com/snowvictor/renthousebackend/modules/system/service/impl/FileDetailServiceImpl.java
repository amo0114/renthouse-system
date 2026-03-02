package com.snowvictor.renthousebackend.modules.system.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.snowvictor.renthousebackend.modules.system.entity.FileDetail;
import com.snowvictor.renthousebackend.modules.system.mapper.FileDetailMapper;
import com.snowvictor.renthousebackend.modules.system.service.FileDetailService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.dromara.x.file.storage.core.FileInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 文件记录表 服务实现类
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Service
public class FileDetailServiceImpl extends ServiceImpl<FileDetailMapper, FileDetail> implements FileDetailService {

    @Autowired
    private FileDetailMapper fileDetailMapper;

    /**
     * 根据业务 ID 获取文件信息
     */
    @Override
    public FileInfo getFileInfoByBusiness(String objectId, String objectType) {
        // 1. 从数据库查出我们的实体类
        FileDetail fileDetail = fileDetailMapper.selectOne(new LambdaQueryWrapper<FileDetail>()
                .eq(FileDetail::getObjectId, objectId)
                .eq(FileDetail::getObjectType, objectType)
                .last("LIMIT 1")); // 确保只取一个，防止脏数据报错

        if (fileDetail == null) {
            return null;
        }

        // 2. 将 FileDetail 转换为 x-file-storage 需要的 FileInfo
        return BeanUtil.copyProperties(fileDetail, FileInfo.class);
    }

    @Override
    public FileDetail getFileDetailByUrl(String url) {
        if (url == null || url.isEmpty()) {
            return null;
        }
        
        // 1. 尝试直接匹配 (兼容数据库存完整 URL 的情况)
        FileDetail file = this.getOne(new LambdaQueryWrapper<FileDetail>()
                .eq(FileDetail::getUrl, url)
                .last("LIMIT 1"));
        if (file != null) {
            return file;
        }

        // 2. 尝试提取文件名匹配 (解决前端传完整URL而数据库存相对路径的问题)
        // 假设 url 结尾是文件名
        if (url.contains("/")) {
            String filename = url.substring(url.lastIndexOf("/") + 1);
            // 排除带参数的情况
            if (filename.contains("?")) {
                filename = filename.substring(0, filename.indexOf("?"));
            }
            
            if (!filename.isEmpty()) {
                file = this.getOne(new LambdaQueryWrapper<FileDetail>()
                        .eq(FileDetail::getFilename, filename)
                        .last("LIMIT 1"));
            }
        }
        return file;
    }
}
