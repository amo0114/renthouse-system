package com.snowvictor.renthousebackend.common.listener;

import cn.hutool.core.util.StrUtil;
import com.snowvictor.renthousebackend.common.constant.MqConstants;
import com.snowvictor.renthousebackend.common.converter.FileConverter;
import com.snowvictor.renthousebackend.common.enums.FileStatusEnum;
import com.snowvictor.renthousebackend.common.file.FileReferenceGuard;
import com.snowvictor.renthousebackend.modules.system.entity.FileDetail;
import com.snowvictor.renthousebackend.modules.system.service.FileDetailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.x.file.storage.core.FileInfo;
import org.dromara.x.file.storage.core.FileStorageService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * @Author: MoYuan
 * @Date: 2026/1/26
 * @Description: 孤儿文件消息消费者
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class FileDeleteListener {

    private final FileStorageService fileStorageService;

    private final FileDetailService fileDetailService;

    private final FileReferenceGuard fileReferenceGuard;

    @RabbitListener(queues = MqConstants.FILE_DELETE_QUEUE)
    public void onMessage(String msgContent) {
        log.info("[MQ]接收到文件物理删除指令: {}", msgContent);

        // 1. 解析消息：可能是 ID，也可能是 URL
        FileDetail fileDetail;
        if (StrUtil.startWithAny(msgContent, "http://", "https://")) {
            fileDetail = fileDetailService.getFileDetailByUrl(msgContent);
        } else {
            fileDetail = fileDetailService.getById(msgContent);
        }

        if (fileDetail == null) {
            log.warn("【MQ】文件记录不存在，忽略删除: {}", msgContent);
            return;
        }

        String fileId = fileDetail.getId();

        // 2. 状态检查（核心保护机制）
        Integer status = fileDetail.getStatus();
        boolean canDelete = status != null
                && (FileStatusEnum.TEMP.getValue().equals(status)
                || FileStatusEnum.TO_DELETE.getValue().equals(status));
        if (!canDelete) {
            log.info("【MQ】文件 {} 状态为 {}，跳过删除", fileId, status);
            return;
        }

        if (fileReferenceGuard.repairIfReferenced(fileDetail)) {
            log.info("【MQ】文件 {} 仍被业务引用，已修正状态，跳过删除", fileId);
            return;
        }

        // 3. 执行物理删除
        FileInfo fileInfo = FileConverter.toFileInfo(fileDetail);
        boolean deleted = fileStorageService.delete(fileInfo);

        if (deleted) {
            log.info("【MQ】文件 {} 物理删除成功", fileId);
            // 确保数据库记录也被移除（x-file-storage 的 delete 方法通常会处理 DB，但这里若是手动管理的 FileDetail，可能需要手动删）
            // 如果 x-file-storage 配置了 FileRecorder，它会自动删库。
        } else {
            log.warn("【MQ】文件 {} 物理删除失败", fileId);
        }
    }
}
