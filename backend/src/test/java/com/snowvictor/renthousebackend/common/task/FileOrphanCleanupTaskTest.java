package com.snowvictor.renthousebackend.common.task;

import com.snowvictor.renthousebackend.common.enums.FileStatusEnum;
import com.snowvictor.renthousebackend.common.file.FileReferenceGuard;
import com.snowvictor.renthousebackend.modules.system.entity.FileDetail;
import com.snowvictor.renthousebackend.modules.system.service.FileDetailService;
import org.dromara.x.file.storage.core.FileStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FileOrphanCleanupTaskTest {

    @Mock
    private FileDetailService fileDetailService;

    @Mock
    private FileStorageService fileStorageService;

    @Mock
    private FileReferenceGuard fileReferenceGuard;

    private FileOrphanCleanupTask task;

    @BeforeEach
    void setUp() {
        task = new FileOrphanCleanupTask(fileDetailService, fileStorageService, fileReferenceGuard);
    }

    @Test
    @DisplayName("定时清理遇到仍被房源图片引用的临时文件时应修正绑定并跳过删除")
    void shouldRepairReferencedTempFileBeforeDeletingOrphans() {
        FileDetail fileDetail = new FileDetail()
                .setId("fid-1")
                .setUrl("upload/house/image/a.jpg")
                .setStatus(FileStatusEnum.TEMP.getValue());
        when(fileDetailService.list(any()))
                .thenReturn(List.of(fileDetail))
                .thenReturn(List.of());
        when(fileReferenceGuard.repairIfReferenced(fileDetail)).thenReturn(true);

        task.fileOrphanCleanupJob();

        verify(fileReferenceGuard).repairIfReferenced(fileDetail);
        verify(fileStorageService, never()).delete(any());
        verify(fileDetailService, never()).removeById(any());
    }
}
