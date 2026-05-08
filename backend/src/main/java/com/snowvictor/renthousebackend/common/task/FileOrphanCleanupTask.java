package com.snowvictor.renthousebackend.common.task;

import cn.hutool.core.collection.CollUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.snowvictor.renthousebackend.common.converter.FileConverter;
import com.snowvictor.renthousebackend.common.enums.FileStatusEnum;
import com.snowvictor.renthousebackend.common.file.FileReferenceGuard;
import com.snowvictor.renthousebackend.modules.system.entity.FileDetail;
import com.snowvictor.renthousebackend.modules.system.service.FileDetailService;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.x.file.storage.core.FileInfo;
import org.dromara.x.file.storage.core.FileStorageService;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * 孤儿文件/待删除文件清理任务
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class FileOrphanCleanupTask {

    private final FileDetailService fileDetailService;

    private final FileStorageService fileStorageService;

    private final FileReferenceGuard fileReferenceGuard;

    /**
     * 每天凌晨 3 点执行: 0 0 3 * * ?
     */
    @XxlJob("fileOrphanCleanupJob")
    public void fileOrphanCleanupJob() {
        XxlJobHelper.log("开始执行孤儿文件清理任务...");
        long startTime = System.currentTimeMillis();
        int deletedCount = 0;

        // 1. 定义过期时间：25小时前 (留足余量，避免误删刚上传还没来得及绑定的)
        LocalDateTime expireTime = LocalDateTime.now().minusHours(25);

        int pageSize = 100;

        // 循环处理，直到查不到数据或无法处理
        while (true) {
            // 查询条件：(状态为 TEMP 或 TO_DELETE) AND 创建时间 < expireTime
            LambdaQueryWrapper<FileDetail> wrapper = new LambdaQueryWrapper<>();
            wrapper.in(FileDetail::getStatus, Arrays.asList(FileStatusEnum.TEMP.getValue(), FileStatusEnum.TO_DELETE.getValue()))
                    .lt(FileDetail::getCreateTime, expireTime)
                    .last("LIMIT " + pageSize); // 限制每次处理数量

            // 每次都查最新的符合条件的数据 (类似于消费队列)
            List<FileDetail> records = fileDetailService.list(wrapper);

            if (CollUtil.isEmpty(records)) {
                break;
            }

            int currentBatchDeleted = 0;
            int currentBatchProgress = 0;
            for (FileDetail fileDetail : records) {
                try {
                    if (fileReferenceGuard.repairIfReferenced(fileDetail)) {
                        currentBatchProgress++;
                        XxlJobHelper.log("检测到文件仍被房源引用，已修正绑定状态: ID={}", fileDetail.getId());
                        continue;
                    }

                    // 1. 物理删除
                    FileInfo fileInfo = FileConverter.toFileInfo(fileDetail);
                    boolean deleted = fileStorageService.delete(fileInfo);

                    // 2. 无论物理删除是否成功（可能是文件本来就不存在），都要清理数据库记录，
                    // 否则下次还会查出来，导致死循环。
                    // 为了安全，如果物理删除返回false，我们可以检查文件是否存在。
                    // x-file-storage 的 delete 如果文件不存在通常也会返回 true 或不报错。
                    // 这里我们假设：只要执行了删除动作，就删库。
                    // 如果真的删除失败抛异常，会进 catch，不删库。

                    if (deleted) {
                        fileDetailService.removeById(fileDetail.getId());
                        currentBatchDeleted++;
                        currentBatchProgress++;
                        deletedCount++;
                        XxlJobHelper.log("成功清理文件: ID={}, URL={}", fileDetail.getId(), fileDetail.getUrl());
                    } else {
                        // 物理删除失败，可能是文件不存在，尝试检查是否存在
                        boolean exists = fileStorageService.exists(fileInfo);
                        if (!exists) {
                            // 文件确实不在了，直接删库
                            fileDetailService.removeById(fileDetail.getId());
                            currentBatchDeleted++;
                            currentBatchProgress++;
                            deletedCount++;
                            XxlJobHelper.log("文件已丢失，修正数据库: ID={}", fileDetail.getId());
                        } else {
                            XxlJobHelper.log("物理删除失败且文件存在，跳过: ID={}", fileDetail.getId());
                        }
                    }
                } catch (Exception e) {
                    XxlJobHelper.log("清理异常: ID={}, Error={}", fileDetail.getId(), e.getMessage());
                }
            }

            // 如果这一批既没有删除成功，也没有修正任何误判引用，强制退出，防止死循环
            if (currentBatchProgress == 0) {
                XxlJobHelper.log("当前批次无法处理任何文件，任务中止，避免死循环。");
                break;
            }
        }

        XxlJobHelper.log("清理任务结束，共清理文件: {} 个，耗时: {} ms", deletedCount, System.currentTimeMillis() - startTime);
    }
}
