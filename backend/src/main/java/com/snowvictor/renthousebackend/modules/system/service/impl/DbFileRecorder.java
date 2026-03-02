package com.snowvictor.renthousebackend.modules.system.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.snowvictor.renthousebackend.modules.system.entity.FileDetail;
import com.snowvictor.renthousebackend.modules.system.mapper.FileDetailMapper;
import org.dromara.x.file.storage.core.FileInfo;
import org.dromara.x.file.storage.core.upload.FilePartInfo; // 注意引入这个
import org.dromara.x.file.storage.core.recorder.FileRecorder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * x-file-storage 文件记录实现类
 * 实现了 FileRecorder 接口的所有 6 个方法
 */
@Service
public class DbFileRecorder implements FileRecorder {

    @Autowired
    private FileDetailMapper fileDetailMapper;

    // ================== 核心方法 (必须实现逻辑) ==================

    /**
     * 1. 保存文件信息
     */
    @Override
    public boolean save(FileInfo fileInfo) {
        FileDetail detail = new FileDetail();
        BeanUtil.copyProperties(fileInfo, detail);

        // 处理附加属性
        if (fileInfo.getAttr() != null) {
            detail.setObjectId((String) fileInfo.getAttr().get("objectId"));
            detail.setObjectType((String) fileInfo.getAttr().get("objectType"));
        }

        int result = fileDetailMapper.insert(detail);
        if (result > 0) {
            // 回填 ID，非常重要
            fileInfo.setId(detail.getId());
            return true;
        }
        return false;
    }

    /**
     * 2. 根据 URL 获取文件信息
     */
    @Override
    public FileInfo getByUrl(String url) {
        FileDetail detail = fileDetailMapper.selectOne(new QueryWrapper<FileDetail>().eq("url", url));
        if (detail == null) {
            return null;
        }

        FileInfo fileInfo = new FileInfo();
        BeanUtil.copyProperties(detail, fileInfo);
        return fileInfo;
    }

    /**
     * 3. 根据 URL 删除文件信息
     */
    @Override
    public boolean delete(String url) {
        return fileDetailMapper.delete(new QueryWrapper<FileDetail>().eq("url", url)) > 0;
    }

    /**
     * 4. 更新文件信息 (新增方法)
     * 当文件的元数据发生变化时会调用此方法
     */
    @Override
    public void update(FileInfo fileInfo) {
        FileDetail detail = new FileDetail();
        BeanUtil.copyProperties(fileInfo, detail);
        // 根据 ID 更新数据库
        fileDetailMapper.updateById(detail);
    }


    // ================== 分片上传相关 (如果不用分片上传，可留空) ==================

    /**
     * 5. 保存分片信息
     * 如果你没有创建 `file_part_detail` 表，这里留空即可
     */
    @Override
    public void saveFilePart(FilePartInfo filePartInfo) {
        // 暂时留空，因为还没建分片表
        // System.out.println("保存分片: " + filePartInfo.getPartNumber());
    }

    /**
     * 6. 删除分片信息
     */
    @Override
    public void deleteFilePartByUploadId(String uploadId) {
        // 暂时留空
        // System.out.println("删除分片 UploadID: " + uploadId);
    }
}