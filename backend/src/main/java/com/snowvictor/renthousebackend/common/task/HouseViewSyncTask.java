package com.snowvictor.renthousebackend.common.task;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.snowvictor.renthousebackend.common.constant.RedisKeyConstants;
import com.snowvictor.renthousebackend.modules.house.mapper.HouseMapper;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Set;

/**
 * 定时同步: 将 Redis 中的浏览量定时同步到数据库
 *
 * 并发安全设计（Processing Key 模式）：
 * 1. 原子地将 delta 移动到 processing key（带时间戳）
 * 2. 写入 MySQL
 * 3. 成功后删除 processing key
 * 4. 失败时 processing key 保留，下次任务检测超时后重试
 *
 * 语义保证：
 * - 数据不丢失：MySQL 失败时 Redis 数据保留
 * - 可能重复：MySQL 成功但确认失败时，超时重试可能导致重复写入
 *
 * 对于浏览量这种累加字段，我们选择“宁可重复不可丢失”的语义，
 * 因为浏览量允许一定误差，但丢失会严重影响用户体验。
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class HouseViewSyncTask {

    private final StringRedisTemplate stringRedisTemplate;
    private final HouseMapper houseMapper;
    private static final String MOVE_BLOCKED_BY_PROCESSING = "__PROCESSING__";

    /**
     * 超时时间（毫秒）：processing key 超过此时间视为需要重试
     */
    private static final long PROCESSING_TIMEOUT_MS = 60_000;

    /**
     * Lua 脚本：原子地将 delta 移动到 processing key。
     * 如果 processing key 已存在，返回特殊标记，避免覆盖处理中数据。
     */
    private static final DefaultRedisScript<String> MOVE_TO_PROCESSING_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('EXISTS', KEYS[2]) == 1 then " +
                    "    return ARGV[2]; " +
                    "end; " +
                    "local delta = redis.call('GET', KEYS[1]); " +
                    "if not delta then " +
                    "    return nil; " +
                    "end; " +
                    "redis.call('SET', KEYS[2], ARGV[1] .. ':' .. delta); " +
                    "redis.call('DEL', KEYS[1]); " +
                    "return delta;",
            String.class
    );

    /**
     * Lua 脚本：确认处理完成，并仅在没有新 delta 时清理 sync_set。
     */
    private static final DefaultRedisScript<Long> CONFIRM_PROCESSING_SCRIPT = new DefaultRedisScript<>(
            "redis.call('DEL', KEYS[1]); " +
                    "if redis.call('EXISTS', KEYS[2]) == 0 then " +
                    "    redis.call('SREM', KEYS[3], KEYS[4]); " +
                    "    return 0; " +
                    "end; " +
                    "return 1;",
            Long.class
    );

    @XxlJob("syncHouseViewCountHandler")
    public void syncViewCount() {
        long startTime = System.currentTimeMillis();
        int successCount = 0;
        int failCount = 0;
        int retryCount = 0;

        // 1. 获取待同步房源 ID 集合
        Set<String> houseIds = stringRedisTemplate.opsForSet().members(RedisKeyConstants.HOUSE_SYNC_SET);
        if (CollUtil.isEmpty(houseIds)) {
            XxlJobHelper.log("无待同步数据");
            return;
        }

        // 2. 检查 processing key 超时项（上次未完成的任务）
        retryCount = checkAndRetryProcessingItems(houseIds);

        // 3. 遍历处理新的 delta
        for (String houseIdStr : houseIds) {
            Long houseId = null;
            Long delta = null;
            String processingKey = RedisKeyConstants.HOUSE_VIEW_PROCESSING + houseIdStr;

            try {
                houseId = Long.valueOf(houseIdStr);

                // Step 1: 原子地将 delta 移动到 processing key
                String deltaStr = stringRedisTemplate.execute(
                        MOVE_TO_PROCESSING_SCRIPT,
                        Arrays.asList(RedisKeyConstants.HOUSE_VIEW_DELTA + houseIdStr, processingKey),
                        String.valueOf(System.currentTimeMillis()),
                        MOVE_BLOCKED_BY_PROCESSING
                );

                if (MOVE_BLOCKED_BY_PROCESSING.equals(deltaStr)) {
                    log.debug("跳过处理中房源: houseId={}", houseIdStr);
                    continue;
                }
                if (StrUtil.isBlank(deltaStr)) {
                    stringRedisTemplate.opsForSet().remove(RedisKeyConstants.HOUSE_SYNC_SET, houseIdStr);
                    continue;
                }
                delta = Long.valueOf(deltaStr);

                // Step 2: 写入 MySQL
                houseMapper.incrementViewCount(houseId, delta);
                evictHouseDetailCache(houseId);

                // Step 3: 成功后确认处理完成，仅在没有新 delta 时清理 sync_set
                Long hasPendingDelta = stringRedisTemplate.execute(
                        CONFIRM_PROCESSING_SCRIPT,
                        Arrays.asList(
                                processingKey,
                                RedisKeyConstants.HOUSE_VIEW_DELTA + houseIdStr,
                                RedisKeyConstants.HOUSE_SYNC_SET,
                                houseIdStr
                        )
                );
                if (hasPendingDelta != null && hasPendingDelta == 1L) {
                    log.debug("processing 完成后仍检测到新增量，保留待下次同步: houseId={}", houseIdStr);
                }

                successCount++;
                log.debug("同步浏览量成功: houseId={}, delta={}", houseIdStr, delta);

            } catch (Exception e) {
                failCount++;
                log.error("同步浏览量失败（将等待超时重试）: houseId={}, delta={}", houseIdStr, delta, e);
            }
        }

        long cost = System.currentTimeMillis() - startTime;
        XxlJobHelper.log("浏览量同步完成: 总数={}, 成功={}, 失败={}, 重试={}, 耗时={}ms",
                houseIds.size(), successCount, failCount, retryCount, cost);
        log.info("[HouseViewSyncTask] done, total={}, success={}, fail={}, retry={}, cost={}ms",
                houseIds.size(), successCount, failCount, retryCount, cost);
    }

    private int checkAndRetryProcessingItems(Set<String> houseIds) {
        int retryCount = 0;
        long now = System.currentTimeMillis();

        for (String houseIdStr : houseIds) {
            String processingKey = RedisKeyConstants.HOUSE_VIEW_PROCESSING + houseIdStr;
            String processingValue = stringRedisTemplate.opsForValue().get(processingKey);

            if (StrUtil.isBlank(processingValue)) {
                continue;
            }

            String[] parts = processingValue.split(":");
            if (parts.length != 2) {
                log.warn("Processing key 格式异常: key={}, value={}", processingKey, processingValue);
                stringRedisTemplate.delete(processingKey);
                continue;
            }

            try {
                long timestamp = Long.parseLong(parts[0]);
                long delta = Long.parseLong(parts[1]);

                if (now - timestamp < PROCESSING_TIMEOUT_MS) {
                    continue;
                }

                Long houseId = Long.valueOf(houseIdStr);
                houseMapper.incrementViewCount(houseId, delta);
                evictHouseDetailCache(houseId);

                Long hasPendingDelta = stringRedisTemplate.execute(
                        CONFIRM_PROCESSING_SCRIPT,
                        Arrays.asList(
                                processingKey,
                                RedisKeyConstants.HOUSE_VIEW_DELTA + houseIdStr,
                                RedisKeyConstants.HOUSE_SYNC_SET,
                                houseIdStr
                        )
                );

                retryCount++;
                if (hasPendingDelta != null && hasPendingDelta == 1L) {
                    log.info("重试超时浏览量同步成功，且存在新 delta 待下次处理: houseId={}, delta={}", houseIdStr, delta);
                } else {
                    log.info("重试超时的浏览量同步成功: houseId={}, delta={}", houseIdStr, delta);
                }
            } catch (Exception e) {
                log.error("重试超时浏览量同步失败: houseIdStr={}", houseIdStr, e);
            }
        }

        return retryCount;
    }

    private void evictHouseDetailCache(Long houseId) {
        try {
            stringRedisTemplate.delete(RedisKeyConstants.HOUSE_DETAIL + houseId);
        } catch (Exception e) {
            log.warn("清理房源详情缓存失败: houseId={}", houseId, e);
        }
    }
}
