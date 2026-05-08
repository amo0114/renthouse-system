package com.snowvictor.renthousebackend.common.file;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.snowvictor.renthousebackend.modules.house.entity.HouseImage;
import com.snowvictor.renthousebackend.modules.house.mapper.HouseImageMapper;
import com.snowvictor.renthousebackend.modules.system.entity.FileDetail;
import com.snowvictor.renthousebackend.modules.system.service.FileUploadService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 删除文件前的业务引用守卫。
 *
 * <p>当前主要兜住房源图片场景：
 * 即使 file_detail.status 仍是 TEMP，只要 house_image 还在引用，就先回写为 BOUND，
 * 防止被 MQ 或定时任务误删。</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class FileReferenceGuard {

    private static final String OBJECT_TYPE_HOUSE = "HOUSE";

    private final HouseImageMapper houseImageMapper;
    private final FileUploadService fileUploadService;

    public boolean repairIfReferenced(FileDetail fileDetail) {
        if (fileDetail == null || StrUtil.isBlank(fileDetail.getId())) {
            return false;
        }

        HouseImage houseImage = findHouseImageByFileId(fileDetail.getId());
        if (houseImage == null) {
            houseImage = findHouseImageByUrl(fileDetail.getUrl(), fileDetail.getFilename());
        }
        if (houseImage == null || houseImage.getHouseId() == null) {
            return false;
        }

        if (StrUtil.isBlank(houseImage.getFileId()) && houseImage.getId() != null) {
            houseImageMapper.updateById(new HouseImage()
                    .setId(houseImage.getId())
                    .setFileId(fileDetail.getId()));
        }

        fileUploadService.bindFiles(List.of(fileDetail.getId()), String.valueOf(houseImage.getHouseId()), OBJECT_TYPE_HOUSE);
        log.info("检测到文件仍被房源引用，已修正绑定状态: fileId={}, houseId={}",
                fileDetail.getId(), houseImage.getHouseId());
        return true;
    }

    private HouseImage findHouseImageByFileId(String fileId) {
        return houseImageMapper.selectOne(new LambdaQueryWrapper<HouseImage>()
                .eq(HouseImage::getFileId, fileId)
                .last("LIMIT 1"));
    }

    private HouseImage findHouseImageByUrl(String url, String filename) {
        if (StrUtil.isBlank(url) && StrUtil.isBlank(filename)) {
            return null;
        }

        LambdaQueryWrapper<HouseImage> wrapper = new LambdaQueryWrapper<>();
        boolean hasCondition = false;

        if (StrUtil.isNotBlank(url)) {
            wrapper.eq(HouseImage::getImgUrl, url);
            hasCondition = true;
        }
        if (StrUtil.isNotBlank(filename)) {
            if (hasCondition) {
                wrapper.or();
            }
            wrapper.like(HouseImage::getImgUrl, filename);
            hasCondition = true;
        }
        if (!hasCondition) {
            return null;
        }

        return houseImageMapper.selectOne(wrapper.last("LIMIT 1"));
    }
}
