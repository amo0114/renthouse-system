package com.snowvictor.renthousebackend.modules.house.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snowvictor.renthousebackend.modules.house.dto.BrowsingHistoryPageDTO;
import com.snowvictor.renthousebackend.modules.house.entity.HouseImage;
import com.snowvictor.renthousebackend.modules.house.mapper.BrowsingHistoryMapper;
import com.snowvictor.renthousebackend.modules.house.support.HouseMediaUrlResolver;
import com.snowvictor.renthousebackend.modules.house.vo.BrowsingHistoryVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BrowsingHistoryServiceImplTest {

    @Test
    @DisplayName("浏览历史分页应将封面图转换为可访问的完整地址")
    void shouldResolveHistoryCoverUrlForDisplay() {
        BrowsingHistoryMapper mapper = mock(BrowsingHistoryMapper.class);
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        HouseMediaUrlResolver resolver = mock(HouseMediaUrlResolver.class);

        BrowsingHistoryVO record = new BrowsingHistoryVO();
        record.setHouseId(12526L);
        record.setCoverUrl("upload/house/image/example.jpg");
        record.setStatus((byte) 1);

        IPage<BrowsingHistoryVO> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(record));

        when(mapper.selectHistoryPage(any(Page.class), eq(1L))).thenReturn(page);
        when(resolver.resolveForDisplay(any(List.class), eq("upload/house/image/example.jpg")))
                .thenReturn(new HouseMediaUrlResolver.ResolvedHouseMedia(
                        List.of("https://files.example.com/upload/house/image/example.jpg"),
                        List.of((String) null),
                        "https://files.example.com/upload/house/image/example.jpg"
                ));

        BrowsingHistoryServiceImpl service = new BrowsingHistoryServiceImpl(redisTemplate, mapper, resolver);

        BrowsingHistoryPageDTO dto = new BrowsingHistoryPageDTO();
        dto.setPageNo(1L);
        dto.setPageSize(10L);

        IPage<BrowsingHistoryVO> result = service.pageHistory(1L, dto);

        assertThat(result.getRecords()).hasSize(1);
        assertThat(result.getRecords().getFirst().getCoverUrl())
                .isEqualTo("https://files.example.com/upload/house/image/example.jpg");
        assertThat(result.getRecords().getFirst().getStatusDesc()).isEqualTo("已发布");
    }
}
