package com.snowvictor.renthousebackend.common.listener;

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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FileDeleteListenerTest {

    @Mock
    private FileStorageService fileStorageService;

    @Mock
    private FileDetailService fileDetailService;

    @Mock
    private FileReferenceGuard fileReferenceGuard;

    private FileDeleteListener listener;

    @BeforeEach
    void setUp() {
        listener = new FileDeleteListener(fileStorageService, fileDetailService, fileReferenceGuard);
    }

    @Test
    @DisplayName("已被房源引用的临时文件收到孤儿删除消息时应跳过物理删除")
    void shouldSkipPhysicalDeleteWhenTempFileIsActuallyReferenced() {
        FileDetail fileDetail = new FileDetail()
                .setId("fid-1")
                .setUrl("upload/house/image/a.jpg")
                .setStatus(FileStatusEnum.TEMP.getValue());
        when(fileDetailService.getById("fid-1")).thenReturn(fileDetail);
        when(fileReferenceGuard.repairIfReferenced(fileDetail)).thenReturn(true);

        listener.onMessage("fid-1");

        verify(fileReferenceGuard).repairIfReferenced(fileDetail);
        verify(fileStorageService, never()).delete(any());
    }
}
