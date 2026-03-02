package com.snowvictor.renthousebackend.modules.system.service;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.snowvictor.renthousebackend.common.constant.MqConstants;
import com.snowvictor.renthousebackend.common.enums.FileStatusEnum;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
import com.snowvictor.renthousebackend.common.utils.FileUrlBuilder;
import com.snowvictor.renthousebackend.modules.system.dto.FileUploadDTO;
import com.snowvictor.renthousebackend.modules.system.entity.FileDetail;
import com.snowvictor.renthousebackend.modules.system.enums.FileBusinessTypeEnum;
import com.snowvictor.renthousebackend.modules.system.mapper.FileDetailMapper;
import com.snowvictor.renthousebackend.modules.system.vo.FileUploadVO;
import lombok.extern.slf4j.Slf4j;
import org.dromara.x.file.storage.core.FileInfo;
import org.dromara.x.file.storage.core.FileStorageService;
import org.dromara.x.file.storage.core.UploadPretreatment;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * 文件上传服务
 * 提供带业务标识的文件上传功能
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Slf4j
@Service
public class FileUploadService {

    @Autowired
    private FileStorageService fileStorageService;

    @Autowired
    private FileUrlBuilder fileUrlBuilder;

    @Autowired
    private RabbitTemplate rabbitTemplate;
    @Autowired
    private FileDetailMapper fileDetailMapper;

    /**
     * 业务绑定：将文件与房源等业务对象关联
     */
    public void bindFiles(List<String> fileIds,String objectId,String objectType){
        if (CollUtil.isEmpty(fileIds)){
            return;
        }
        LambdaUpdateWrapper<FileDetail> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FileDetail::getId,fileIds)
                .set(FileDetail::getStatus, FileStatusEnum.BOUND)
                .set(FileDetail::getObjectId,objectId)
                .set(FileDetail::getObjectType,objectType);
        fileDetailMapper.update(null,wrapper);

    }
    /**
     * 发送删除消息（逻辑删除并通知 MQ）
     * 默认延迟30秒
     */
    public void removeFileAsync(String fileId){
        removeFileAsync(fileId, 30 * 1000);
    }

    /**
     * 发送删除消息（支持自定义延迟）
     * @param fileId 文件ID
     * @param delayMillis 延迟毫秒数
     */
    public void removeFileAsync(String fileId, Integer delayMillis){
        // 1. 数据库状态预改
        fileDetailMapper.update(null,new LambdaUpdateWrapper<FileDetail>()
                .eq(FileDetail::getId,fileId)
                //待删除状态
                .set(FileDetail::getStatus,FileStatusEnum.TO_DELETE));
        // 2.发送MQ
        rabbitTemplate.convertAndSend(
                MqConstants.FILE_EXCHANGE,
                MqConstants.FILE_DELETE_ROUTING_KEY,
                fileId,
                message -> {
                    message.getMessageProperties().setHeader("x-delay", delayMillis);
                    return message;
                }
        );
    }

    /**
     * 带业务标识的文件上传（推荐使用）
     *
     * @param file      上传的文件
     * @param uploadDTO 业务参数
     * @return 文件上传结果
     */
    public FileUploadVO uploadWithBusiness(MultipartFile file, FileUploadDTO uploadDTO) {
        // 1. 参数校验
        if (file == null || file.isEmpty()) {
            throw new BusinessException("上传文件不能为空");
        }

        if (uploadDTO.getBusinessType() == null) {
            throw new BusinessException("业务类型不能为空");
        }

        // 2. 获取业务类型枚举
        FileBusinessTypeEnum businessType = uploadDTO.getBusinessType();
        log.info("文件上传 - 业务类型：{}，原始文件名：{}", businessType.getDescription(), file.getOriginalFilename());

        // 3. 文件类型校验
        String contentType = file.getContentType();
        if (!businessType.isTypeAllowed(contentType)) {
            throw new BusinessException(String.format("不支持的文件类型：%s，允许的类型：%s",
                    contentType, businessType.getAllowedTypes()));
        }

        // 4. 文件大小校验
        long fileSize = file.getSize();
        if (!businessType.isSizeAllowed(fileSize)) {
            throw new BusinessException(String.format("文件大小超过限制，最大允许：%dMB",
                    businessType.getMaxSize() / 1024 / 1024));
        }

        // 5. 构建存储路径
        String storagePath = buildStoragePath(businessType, uploadDTO.getObjectId());

        // 6. 构建上传参数
        UploadPretreatment uploadPretreatment = fileStorageService.of(file)
                .setPath(storagePath)
                .setObjectId(uploadDTO.getObjectId())
                .setObjectType(StrUtil.isNotBlank(uploadDTO.getObjectType())
                        ? uploadDTO.getObjectType()
                        : businessType.name())
                .putAttr("businessType", businessType.name())
                .putAttr("businessDescription", businessType.getDescription())
                .putAttr("uploadTime", LocalDateTime.now().toString());

        // 7. 自定义文件名（可选）
        if (StrUtil.isNotBlank(uploadDTO.getCustomFilename())) {
            uploadPretreatment.setSaveFilename(uploadDTO.getCustomFilename());
        } else {
            // 使用 UUID 生成唯一文件名，保留原始扩展名
            String ext = getFileExtension(file.getOriginalFilename());
            uploadPretreatment.setSaveFilename(IdUtil.fastSimpleUUID() + ext);
        }

        // 8. 根据业务类型决定是否生成缩略图
        if (businessType.isGenerateThumbnail() && isImage(contentType)) {
            log.info("图片文件，生成缩略图：200x200");
            uploadPretreatment.thumbnail(th -> th.size(200, 200));
        }

        // 9. 执行上传
        FileInfo fileInfo = uploadPretreatment.upload();
        log.info("文件上传成功 - ID：{}，URL：{}", fileInfo.getId(), fileInfo.getUrl());

        // 如果有业务对象ID，立即绑定，避免被当作孤儿文件清理
        if (StrUtil.isNotBlank(uploadDTO.getObjectId())) {
            String objectType = StrUtil.isNotBlank(uploadDTO.getObjectType())
                    ? uploadDTO.getObjectType()
                    : businessType.name();
            bindFiles(List.of(fileInfo.getId()), uploadDTO.getObjectId(), objectType);
        }

        // 发送孤儿文件检查消息（延迟24小时）
        // 如果24小时后状态仍为 TEMP/UNBOUND，FileDeleteListener 将会执行物理删除
        rabbitTemplate.convertAndSend(
                MqConstants.FILE_EXCHANGE,
                MqConstants.FILE_DELETE_ROUTING_KEY,
                fileInfo.getId(),
                message -> {
                    message.getMessageProperties().setHeader("x-delay", 24 * 60 * 60 * 1000); // 24小时
                    return message;
                }
        );

        // 10. 构建返回结果
        return buildFileUploadVO(fileInfo, businessType);
    }

    /**
     * 构建存储路径
     * 格式：{pathPrefix}/{objectId}/  或  {pathPrefix}/
     */
    private String buildStoragePath(FileBusinessTypeEnum businessType, String objectId) {
        String basePath = businessType.getPathPrefix();

        // 如果有 objectId，则在路径中加入 objectId
        if (StrUtil.isNotBlank(objectId)) {
            return basePath + "/" + objectId + "/";
        }

        return basePath + "/";
    }

    /**
     * 简化的文件上传（兼容旧接口）
     */
    public FileUploadVO simpleUpload(MultipartFile file) {
        FileUploadDTO uploadDTO = new FileUploadDTO();
        uploadDTO.setBusinessType(FileBusinessTypeEnum.COMMON_FILE);
        return uploadWithBusiness(file, uploadDTO);
    }

    /**
     * 构建返回VO
     */
    private FileUploadVO buildFileUploadVO(FileInfo fileInfo, FileBusinessTypeEnum businessType) {
        String platform = fileInfo.getPlatform();

        return FileUploadVO.builder()
                .fileId(fileInfo.getId())
                // 相对路径
                .url(fileInfo.getUrl())
                // 完整访问URL（动态拼接）
                .fullUrl(fileUrlBuilder.buildFullUrl(fileInfo.getUrl(), platform))
                // 缩略图相对路径
                .thumbnailUrl(fileInfo.getThUrl())
                // 缩略图完整URL（动态拼接）
                .thumbnailFullUrl(fileUrlBuilder.buildFullUrl(fileInfo.getThUrl(), platform))
                // 存储平台
                .platform(platform)
                .originalFilename(fileInfo.getOriginalFilename())
                .filename(fileInfo.getFilename())
                .size(fileInfo.getSize())
                .ext(fileInfo.getExt())
                .contentType(fileInfo.getContentType())
                .businessType(businessType.name())
                .objectId(fileInfo.getObjectId())
                .objectType(fileInfo.getObjectType())
                .createTime(LocalDateTime.now())
                .build();
    }

    /**
     * 获取文件扩展名
     */
    private String getFileExtension(String filename) {
        if (StrUtil.isBlank(filename)) {
            return "";
        }
        int lastDot = filename.lastIndexOf('.');
        return lastDot > 0 ? filename.substring(lastDot) : "";
    }

    /**
     * 判断是否为图片
     */
    private boolean isImage(String contentType) {
        return contentType != null && contentType.startsWith("image/");
    }
}

