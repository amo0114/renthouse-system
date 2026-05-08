package com.snowvictor.renthousebackend.modules.house.support;

import com.snowvictor.renthousebackend.common.config.FileDomainProperties;
import com.snowvictor.renthousebackend.common.utils.FileUrlBuilder;
import com.snowvictor.renthousebackend.modules.house.entity.HouseImage;
import com.snowvictor.renthousebackend.modules.system.entity.FileDetail;
import com.snowvictor.renthousebackend.modules.system.service.FileDetailService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HouseMediaUrlResolverTest {

    @Test
    @DisplayName("详情回显应统一输出当前可访问的完整图片地址，并同步修正封面图")
    void shouldResolveDisplayUrlsAndCoverUrl() {
        FileDetailService fileDetailService = mock(FileDetailService.class);
        when(fileDetailService.getById("fid-1")).thenReturn(fileDetail("fid-1", "upload/house/image/current-a.jpg", "minio-1"));
        when(fileDetailService.getFileDetailByUrl("upload/house/image/b.jpg")).thenReturn(null);

        HouseMediaUrlResolver resolver = new HouseMediaUrlResolver(fileDetailService, createFileUrlBuilder());

        HouseImage first = new HouseImage().setImgUrl("https://old-cdn.example.com/upload/house/image/legacy-a.jpg").setFileId("fid-1");
        HouseImage second = new HouseImage().setImgUrl("upload/house/image/b.jpg").setFileId(null);

        HouseMediaUrlResolver.ResolvedHouseMedia resolved = resolver.resolveForDisplay(
                List.of(first, second),
                "https://old-cdn.example.com/upload/house/image/legacy-a.jpg"
        );

        assertThat(resolved.images())
                .containsExactly(
                        "https://files.example.com/upload/house/image/current-a.jpg",
                        "https://files.example.com/upload/house/image/b.jpg"
                );
        assertThat(resolved.coverUrl()).isEqualTo("https://files.example.com/upload/house/image/current-a.jpg");
        assertThat(resolved.imageIds()).containsExactly("fid-1", null);
    }

    @Test
    @DisplayName("入库前应尽量归一化为相对路径，避免保存旧域名完整URL")
    void shouldNormalizeStorageUrl() {
        FileDetailService fileDetailService = mock(FileDetailService.class);
        when(fileDetailService.getById("fid-1")).thenReturn(fileDetail("fid-1", "upload/house/image/current-a.jpg", "minio-1"));
        when(fileDetailService.getFileDetailByUrl("https://files.example.com/upload/house/image/b.jpg"))
                .thenReturn(fileDetail("fid-2", "upload/house/image/b.jpg", "minio-1"));

        HouseMediaUrlResolver resolver = new HouseMediaUrlResolver(fileDetailService, createFileUrlBuilder());

        assertThat(resolver.normalizeUrlForStorage("https://old-cdn.example.com/upload/house/image/legacy-a.jpg", "fid-1"))
                .isEqualTo("upload/house/image/current-a.jpg");
        assertThat(resolver.normalizeUrlForStorage("https://files.example.com/upload/house/image/b.jpg", null))
                .isEqualTo("upload/house/image/b.jpg");
    }

    private static FileUrlBuilder createFileUrlBuilder() {
        FileDomainProperties properties = new FileDomainProperties();
        properties.setMinio("https://files.example.com/");
        FileUrlBuilder builder = new FileUrlBuilder();
        ReflectionTestUtils.setField(builder, "fileDomainProperties", properties);
        return builder;
    }

    private static FileDetail fileDetail(String id, String url, String platform) {
        return new FileDetail()
                .setId(id)
                .setUrl(url)
                .setPlatform(platform);
    }
}
