package com.snowvictor.renthousebackend.modules.house.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snowvictor.renthousebackend.modules.house.dto.BrowsingHistoryPageDTO;
import com.snowvictor.renthousebackend.modules.house.entity.HouseImage;
import com.snowvictor.renthousebackend.modules.house.enums.HouseStatusEnum;
import com.snowvictor.renthousebackend.modules.house.support.HouseMediaUrlResolver;
import com.snowvictor.renthousebackend.modules.house.vo.BrowsingHistoryVO;
import cn.hutool.core.util.IdUtil;
import com.snowvictor.renthousebackend.modules.house.entity.BrowsingHistory;
import com.snowvictor.renthousebackend.modules.house.mapper.BrowsingHistoryMapper;
import com.snowvictor.renthousebackend.modules.house.service.BrowsingHistoryService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * <p>
 * 浏览记录表 服务实现类
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Service
@RequiredArgsConstructor
public class BrowsingHistoryServiceImpl extends ServiceImpl<BrowsingHistoryMapper, BrowsingHistory> implements BrowsingHistoryService {

    private final StringRedisTemplate stringRedisTemplate;
    private final BrowsingHistoryMapper browsingHistoryMapper;
    private final HouseMediaUrlResolver houseMediaUrlResolver;

    /**
     * 浏览历史记录
     * @param userId 用户id
     * @param houseId 房源id
     */
    @Override
    public void upsert(Long userId, Long houseId) {
        String key = "bh:" + userId + ":" + houseId;

        // 5分钟内只记录一次,防止用户频繁浏览同一房源
        Boolean first = stringRedisTemplate.opsForValue()
                .setIfAbsent(key, "1", 5, TimeUnit.MINUTES);

        if (Boolean.FALSE.equals(first)) {
            return;
        }

        browsingHistoryMapper.upsert(
                IdUtil.getSnowflakeNextId(),
                userId,
                houseId
        );
    }

    /**
     * 浏览历史分页查询
     * @param userId 当前用户ID
     * @param dto 查询参数
     * @return 分页结果
     */
    @Override
    public IPage<BrowsingHistoryVO> pageHistory(Long userId, BrowsingHistoryPageDTO dto) {
        Page<BrowsingHistory> page = new Page<>(dto.getPageNo(), dto.getPageSize());
        
        IPage<BrowsingHistoryVO> resultPage = browsingHistoryMapper.selectHistoryPage(page, userId);
        
        // 补充状态描述等信息
        resultPage.getRecords().forEach(vo -> {
            vo.setCoverUrl(resolveCoverUrl(vo.getCoverUrl()));
            if (vo.getStatus() != null) {
                HouseStatusEnum statusEnum = HouseStatusEnum.fromCode(vo.getStatus().intValue());
                vo.setStatusDesc(statusEnum != null ? statusEnum.getName() : "未知");
            }
        });
        
        return resultPage;
    }

    /**
     * 删除单条浏览记录
     */
    @Override
    public void deleteHistory(Long userId, Long houseId) {
        this.lambdaUpdate()
                .eq(BrowsingHistory::getUserId, userId)
                .eq(BrowsingHistory::getHouseId, houseId)
                .remove();
    }

    /**
     * 清空当前用户的所有浏览记录
     */
    @Override
    @Transactional
    public void clearHistory(Long userId) {

        // 1. 查出用户所有浏览记录（拿到 houseId）
        List<Long> houseIds = this.lambdaQuery()
                .eq(BrowsingHistory::getUserId, userId)
                .list()
                .stream()
                .map(BrowsingHistory::getHouseId)
                .toList();

        // 2. 删除数据库
        this.lambdaUpdate()
                .eq(BrowsingHistory::getUserId, userId)
                .remove();

        // 3. 删除 Redis 防抖 Key
        if (!houseIds.isEmpty()) {
            List<String> keys = houseIds.stream()
                    .map(houseId -> "bh:" + userId + ":" + houseId)
                    .toList();

            stringRedisTemplate.delete(keys);
        }
    }

    private String resolveCoverUrl(String rawCoverUrl) {
        if (rawCoverUrl == null || rawCoverUrl.isBlank()) {
            return rawCoverUrl;
        }

        HouseImage coverImage = new HouseImage().setImgUrl(rawCoverUrl);
        return houseMediaUrlResolver.resolveForDisplay(List.of(coverImage), rawCoverUrl).coverUrl();
    }

}
