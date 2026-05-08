package com.snowvictor.renthousebackend.common.file;

import com.snowvictor.renthousebackend.modules.house.entity.HouseImage;
import com.snowvictor.renthousebackend.modules.house.mapper.HouseImageMapper;
import com.snowvictor.renthousebackend.modules.system.entity.FileDetail;
import com.snowvictor.renthousebackend.modules.system.service.FileUploadService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FileReferenceGuardTest {

    @Mock
    private HouseImageMapper houseImageMapper;

    @Mock
    private FileUploadService fileUploadService;

    private FileReferenceGuard guard;

    @BeforeEach
    void setUp() {
        guard = new FileReferenceGuard(houseImageMapper, fileUploadService);
    }

    @Test
    @DisplayName("已被房源图片通过 fileId 引用的文件应修正为已绑定状态")
    void shouldRepairReferencedHouseImageByFileId() {
        FileDetail fileDetail = new FileDetail()
                .setId("fid-1")
                .setUrl("upload/house/image/a.jpg")
                .setFilename("a.jpg");
        when(houseImageMapper.selectOne(any()))
                .thenReturn(new HouseImage().setHouseId(88L).setFileId("fid-1"));

        boolean repaired = guard.repairIfReferenced(fileDetail);

        assertThat(repaired).isTrue();
        verify(fileUploadService).bindFiles(List.of("fid-1"), "88", "HOUSE");
    }

    @Test
    @DisplayName("缺少 fileId 关联时应回退到图片 URL 继续识别房源引用")
    void shouldFallbackToUrlWhenFileIdReferenceMissing() {
        FileDetail fileDetail = new FileDetail()
                .setId("fid-2")
                .setUrl("upload/house/image/b.jpg")
                .setFilename("b.jpg");
        HouseImage referencedImage = new HouseImage()
                .setId(123L)
                .setHouseId(99L)
                .setImgUrl("https://files.example.com/upload/house/image/b.jpg");
        when(houseImageMapper.selectOne(any()))
                .thenReturn(null)
                .thenReturn(referencedImage);

        boolean repaired = guard.repairIfReferenced(fileDetail);

        assertThat(repaired).isTrue();
        verify(houseImageMapper, times(2)).selectOne(any());
        verify(houseImageMapper).updateById(any(HouseImage.class));
        verify(fileUploadService).bindFiles(List.of("fid-2"), "99", "HOUSE");
    }

    @Test
    @DisplayName("没有任何业务引用时不应错误回写绑定状态")
    void shouldReturnFalseWhenNoBusinessReferenceExists() {
        FileDetail fileDetail = new FileDetail()
                .setId("fid-3")
                .setUrl("upload/house/image/c.jpg")
                .setFilename("c.jpg");
        when(houseImageMapper.selectOne(any())).thenReturn(null);

        boolean repaired = guard.repairIfReferenced(fileDetail);

        assertThat(repaired).isFalse();
        verify(fileUploadService, never()).bindFiles(any(), any(), any());
    }
}
