package com.snowvictor.renthousebackend.modules.house.cache;

import cn.hutool.json.JSONUtil;
import com.snowvictor.renthousebackend.common.constant.RedisKeyConstants;
import com.snowvictor.renthousebackend.modules.house.vo.HouseDetailVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * 房源详情缓存管理器
 *
 * <p>职责：封装所有 Redis 缓存操作
 * <ul>
 *   <li>从缓存获取房源详情</li>
 *   <li>保存房源详情到缓存</li>
 *   <li>修补缓存数据</li>
 *   <li>删除缓存</li>
 * </ul>
 *
 * <p>重构说明：
 * <ul>
 *   <li>从 HouseServiceImpl.getDetail() 中提取缓存逻辑</li>
 *   <li>遵循单一职责原则，仅负责缓存管理</li>
 *   <li>简化服务层代码，提高可测试性</li>
 * </ul>
 *
 * @author MoYuan
 * @since 2026-03-25
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class HouseDetailCacheManager {

    private final StringRedisTemplate stringRedisTemplate;

    private static final String CACHE_KEY_PREFIX = RedisKeyConstants.HOUSE_DETAIL;
    private static final Duration CACHE_TTL = Duration.ofHours(1);
    private static final Duration CACHE_TTL_NULL = Duration.ofMinutes(5); // 空值缓存时间

    /**
     * 从缓存获取房源详情
     *
     * @param id 房源ID
     * @return 房源详情（Optional）
     */
    public Optional<HouseDetailVO> getFromCache(Long id) {
        if (id == null) {
            return Optional.empty();
        }

        try {
            String key = buildKey(id);
            String json = stringRedisTemplate.opsForValue().get(key);

            if (json == null) {
                log.debug("缓存未命中: houseId={}", id);
                return Optional.empty();
            }

            // 检查是否是空值缓存
            if ("null".equals(json)) {
                log.debug("空值缓存命中: houseId={}", id);
                return Optional.empty();
            }

            HouseDetailVO detail = JSONUtil.toBean(json, HouseDetailVO.class);
            log.debug("缓存命中: houseId={}", id);
            return Optional.of(detail);

        } catch (Exception e) {
            log.error("缓存读取失败: houseId={}", id, e);
            return Optional.empty();
        }
    }

    /**
     * 保存房源详情到缓存
     *
     * @param id     房源ID
     * @param detail 房源详情
     */
    public void saveToCache(Long id, HouseDetailVO detail) {
        if (id == null || detail == null) {
            return;
        }

        try {
            String key = buildKey(id);
            String json = JSONUtil.toJsonStr(detail);
            // 随机 TTL 避免缓存雪崩
            long ttlSeconds = CACHE_TTL.getSeconds() + (long) (Math.random() * 300);
            stringRedisTemplate.opsForValue().set(key, json, Duration.ofSeconds(ttlSeconds));
            log.debug("缓存已保存: houseId={}, ttl={}s", id, ttlSeconds);
        } catch (Exception e) {
            log.error("缓存保存失败: houseId={}", id, e);
        }
    }

    /**
     * 缓存空值（防止缓存穿透）
     *
     * @param id 房源ID
     */
    public void cacheNullValue(Long id) {
        if (id == null) {
            return;
        }

        try {
            String key = buildKey(id);
            stringRedisTemplate.opsForValue().set(key, "null", CACHE_TTL_NULL);
            log.debug("空值已缓存: houseId={}", id);
        } catch (Exception e) {
            log.error("空值缓存失败: houseId={}", id, e);
        }
    }

    /**
     * 修补缓存数据（部分更新）
     *
     * @param id      房源ID
     * @param patcher 修补函数
     */
    public void patchCache(Long id, Consumer<HouseDetailVO> patcher) {
        if (id == null || patcher == null) {
            return;
        }

        getFromCache(id).ifPresent(detail -> {
            try {
                patcher.accept(detail);
                saveToCache(id, detail);
                log.debug("缓存已修补: houseId={}", id);
            } catch (Exception e) {
                log.error("缓存修补失败: houseId={}", id, e);
            }
        });
    }

    /**
     * 删除缓存
     *
     * @param id 房源ID
     */
    public void evictCache(Long id) {
        if (id == null) {
            return;
        }

        try {
            String key = buildKey(id);
            stringRedisTemplate.delete(key);
            log.debug("缓存已删除: houseId={}", id);
        } catch (Exception e) {
            log.error("缓存删除失败: houseId={}", id, e);
        }
    }

    /**
     * 批量删除缓存
     *
     * @param ids 房源ID列表
     */
    public void evictCacheBatch(Iterable<Long> ids) {
        if (ids == null) {
            return;
        }

        for (Long id : ids) {
            evictCache(id);
        }
    }

    /**
     * 构建缓存键
     */
    private String buildKey(Long id) {
        return CACHE_KEY_PREFIX + id;
    }
}
