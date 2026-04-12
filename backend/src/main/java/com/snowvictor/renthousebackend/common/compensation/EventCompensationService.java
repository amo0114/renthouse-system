package com.snowvictor.renthousebackend.common.compensation;

import cn.hutool.core.util.IdUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.snowvictor.renthousebackend.common.entity.EventCompensation;
import com.snowvictor.renthousebackend.common.enums.CompensationStatusEnum;
import com.snowvictor.renthousebackend.common.mapper.EventCompensationMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 事件补偿服务
 *
 * <p>负责管理 AFTER_COMMIT 事件失败后的补偿记录，支持自动重试机制。
 *
 * <p>重试策略：指数退避，1m -> 5m -> 30m -> 2h -> 24h，最多 5 次
 *
 * <p>并发安全：使用 CAS 状态更新，避免多执行器重复处理同一条记录。
 *
 * @author MoYuan
 * @since 2026-03-28
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EventCompensationService extends ServiceImpl<EventCompensationMapper, EventCompensation> {

    /**
     * 最大重试次数
     */
    private static final int MAX_RETRY_COUNT = 5;

    /**
     * 重试间隔（分钟）：1, 5, 30, 120, 1440
     */
    private static final int[] RETRY_INTERVALS_MINUTES = {1, 5, 30, 120, 1440};

    /**
     * 处理中状态标记（用于并发控制）
     */
    private static final int STATUS_PROCESSING = -1;

    /**
     * PROCESSING 状态超时时间（分钟）
     * 超过此时间的 PROCESSING 记录将被视为执行器崩溃，恢复为 PENDING 重试
     */
    private static final int PROCESSING_TIMEOUT_MINUTES = 30;

    /**
     * 创建补偿记录
     *
     * @param eventType 事件类型
     * @param bizId     业务ID
     * @param payload   事件载荷
     * @return 是否创建成功（若已存在则返回false）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean createCompensation(String eventType, Long bizId, Object payload) {
        // 检查是否已存在相同事件的补偿记录（幂等）
        // 包含 PROCESSING 状态，防止执行器正在处理时重复创建
        Long existingCount = this.lambdaQuery()
                .eq(EventCompensation::getEventType, eventType)
                .eq(EventCompensation::getBizId, bizId)
                .in(EventCompensation::getStatus,
                        CompensationStatusEnum.PENDING.getCode(),
                        CompensationStatusEnum.FAILED.getCode(),
                        STATUS_PROCESSING)
                .count();

        if (existingCount > 0) {
            log.warn("[COMPENSATION] 补偿记录已存在，跳过创建: eventType={}, bizId={}", eventType, bizId);
            return false;
        }

        EventCompensation compensation = new EventCompensation();
        compensation.setId(IdUtil.getSnowflakeNextId());
        compensation.setEventType(eventType);
        compensation.setBizId(bizId);
        compensation.setPayload(payload != null ? JSONUtil.toJsonStr(payload) : null);
        compensation.setStatus(CompensationStatusEnum.PENDING.getCode());
        compensation.setRetryCount(0);
        compensation.setNextRetryTime(LocalDateTime.now().plusMinutes(RETRY_INTERVALS_MINUTES[0]));
        compensation.setCreateTime(LocalDateTime.now());

        this.save(compensation);
        log.info("[COMPENSATION] 创建补偿记录: id={}, eventType={}, bizId={}", compensation.getId(), eventType, bizId);
        return true;
    }

    /**
     * 尝试抢占补偿记录（CAS 锁定）
     *
     * <p>将状态从 PENDING 改为 PROCESSING，确保同一记录不会被多个执行器同时处理。
     *
     * <p>使用 STATUS_PROCESSING 作为临时锁定标记：
     * <ul>
     *   <li>处理成功后状态变为 SUCCESS</li>
     *   <li>处理失败后状态恢复为 PENDING 或变为 FAILED</li>
     *   <li>PROCESSING 状态的记录不会被其他执行器锁定</li>
     * </ul>
     *
     * @param id 补偿记录ID
     * @return 是否抢占成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean tryLock(Long id) {
        // CAS 更新：只有 PENDING 状态且 nextRetryTime <= now 的记录才能被锁定
        // 关键：将状态改为 PROCESSING，防止其他执行器重复锁定
        return this.lambdaUpdate()
                .eq(EventCompensation::getId, id)
                .eq(EventCompensation::getStatus, CompensationStatusEnum.PENDING.getCode())
                .le(EventCompensation::getNextRetryTime, LocalDateTime.now())
                .set(EventCompensation::getStatus, STATUS_PROCESSING)
                .set(EventCompensation::getUpdateTime, LocalDateTime.now())
                .update();
    }

    /**
     * 标记补偿成功
     *
     * <p>状态检查：只有 PROCESSING 状态的记录才能标记成功，防止旧执行器覆盖新执行器的结果。
     *
     * @param id 补偿记录ID
     * @return 是否更新成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean markSuccess(Long id) {
        // CAS 更新：只有 PROCESSING 状态才能标记成功，防止旧执行器覆盖
        boolean updated = this.lambdaUpdate()
                .eq(EventCompensation::getId, id)
                .eq(EventCompensation::getStatus, STATUS_PROCESSING)  // 状态检查
                .set(EventCompensation::getStatus, CompensationStatusEnum.SUCCESS.getCode())
                .set(EventCompensation::getUpdateTime, LocalDateTime.now())
                .update();

        if (updated) {
            log.info("[COMPENSATION] 补偿成功: id={}", id);
        } else {
            log.warn("[COMPENSATION] 标记成功失败，记录可能已被其他执行器处理: id={}", id);
        }
        return updated;
    }

    /**
     * 标记补偿失败并计算下次重试时间
     *
     * <p>状态检查：只有 PROCESSING 状态的记录才能标记失败，防止旧执行器覆盖新执行器的结果。
     *
     * @param id        补偿记录ID
     * @param errorMsg  错误信息
     * @return 是否更新成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean markFailed(Long id, String errorMsg) {
        EventCompensation compensation = this.getById(id);
        if (compensation == null) {
            return false;
        }

        int newRetryCount = compensation.getRetryCount() + 1;
        Integer newStatus;
        LocalDateTime nextRetryTime = null;

        if (newRetryCount >= MAX_RETRY_COUNT) {
            // 超过最大重试次数，标记为失败
            newStatus = CompensationStatusEnum.FAILED.getCode();
            log.error("[COMPENSATION] 补偿失败，已达最大重试次数: id={}, retryCount={}", id, newRetryCount);
        } else {
            // 计算下次重试时间
            newStatus = CompensationStatusEnum.PENDING.getCode();
            int intervalMinutes = RETRY_INTERVALS_MINUTES[Math.min(newRetryCount, RETRY_INTERVALS_MINUTES.length - 1)];
            nextRetryTime = LocalDateTime.now().plusMinutes(intervalMinutes);
            log.warn("[COMPENSATION] 补偿失败，将重试: id={}, retryCount={}, nextRetryTime={}", id, newRetryCount, nextRetryTime);
        }

        // CAS 更新：只有 PROCESSING 状态才能标记失败，防止旧执行器覆盖
        return this.lambdaUpdate()
                .eq(EventCompensation::getId, id)
                .eq(EventCompensation::getStatus, STATUS_PROCESSING)  // 状态检查
                .set(EventCompensation::getStatus, newStatus)
                .set(EventCompensation::getRetryCount, newRetryCount)
                .set(EventCompensation::getNextRetryTime, nextRetryTime)
                .set(EventCompensation::getLastError, truncateError(errorMsg))
                .set(EventCompensation::getUpdateTime, LocalDateTime.now())
                .update();
    }

    /**
     * 查询待重试的补偿记录
     *
     * <p>仅查询不锁定，锁定由 tryLock 方法负责。
     *
     * <p>包含两种记录：
     * <ul>
     *   <li>PENDING 状态且 nextRetryTime <= now</li>
     *   <li>PROCESSING 状态超时的记录（执行器崩溃恢复）</li>
     * </ul>
     *
     * @param limit 查询数量限制
     * @return 待重试的补偿记录列表
     */
    public List<EventCompensation> fetchPendingCompensations(int limit) {
        LocalDateTime processingTimeout = LocalDateTime.now().minusMinutes(PROCESSING_TIMEOUT_MINUTES);

        // 先恢复超时的 PROCESSING 记录为 PENDING
        recoverTimedOutProcessing(processingTimeout);

        // 查询 PENDING 状态且到期的记录
        return this.lambdaQuery()
                .eq(EventCompensation::getStatus, CompensationStatusEnum.PENDING.getCode())
                .le(EventCompensation::getNextRetryTime, LocalDateTime.now())
                .orderByAsc(EventCompensation::getNextRetryTime)
                .last("LIMIT " + limit)
                .list();
    }

    /**
     * 恢复超时的 PROCESSING 记录
     *
     * <p>如果执行器在 tryLock() 后、markSuccess()/markFailed() 前崩溃，
     * 记录会卡在 PROCESSING 状态。此方法将这些记录恢复为 PENDING 以便重试。
     *
     * <p>并发安全：同时递增 retryCount，防止无限重试绕过 MAX_RETRY_COUNT 约束。
     *
     * @param timeoutThreshold 超时阈值（updateTime 早于此时间的 PROCESSING 记录将被恢复）
     */
    @Transactional(rollbackFor = Exception.class)
    public void recoverTimedOutProcessing(LocalDateTime timeoutThreshold) {
        // 1. 先查询超时的 PROCESSING 记录
        List<EventCompensation> timedOutRecords = this.lambdaQuery()
                .eq(EventCompensation::getStatus, STATUS_PROCESSING)
                .lt(EventCompensation::getUpdateTime, timeoutThreshold)
                .list();

        if (timedOutRecords.isEmpty()) {
            return;
        }

        // 2. 逐条处理，递增 retryCount 并判断是否达到最大次数
        for (EventCompensation record : timedOutRecords) {
            int newRetryCount = record.getRetryCount() + 1;

            if (newRetryCount >= MAX_RETRY_COUNT) {
                // 达到最大重试次数，标记为 FAILED
                this.lambdaUpdate()
                        .eq(EventCompensation::getId, record.getId())
                        .eq(EventCompensation::getStatus, STATUS_PROCESSING)
                        .set(EventCompensation::getStatus, CompensationStatusEnum.FAILED.getCode())
                        .set(EventCompensation::getRetryCount, newRetryCount)
                        .set(EventCompensation::getLastError, "执行器超时，已达最大重试次数")
                        .set(EventCompensation::getUpdateTime, LocalDateTime.now())
                        .update();
                log.error("[COMPENSATION] 超时恢复达到最大重试次数，标记为失败: id={}, retryCount={}",
                        record.getId(), newRetryCount);
            } else {
                // 恢复为 PENDING 并递增 retryCount
                int intervalMinutes = RETRY_INTERVALS_MINUTES[Math.min(newRetryCount, RETRY_INTERVALS_MINUTES.length - 1)];
                LocalDateTime nextRetryTime = LocalDateTime.now().plusMinutes(intervalMinutes);

                this.lambdaUpdate()
                        .eq(EventCompensation::getId, record.getId())
                        .eq(EventCompensation::getStatus, STATUS_PROCESSING)
                        .set(EventCompensation::getStatus, CompensationStatusEnum.PENDING.getCode())
                        .set(EventCompensation::getRetryCount, newRetryCount)
                        .set(EventCompensation::getNextRetryTime, nextRetryTime)
                        .set(EventCompensation::getUpdateTime, LocalDateTime.now())
                        .update();
                log.warn("[COMPENSATION] 恢复超时 PROCESSING 记录: id={}, retryCount={}, nextRetryTime={}",
                        record.getId(), newRetryCount, nextRetryTime);
            }
        }
    }

    /**
     * 批量锁定并获取补偿记录
     *
     * <p>原子操作：查询 -> 逐条锁定 -> 返回成功锁定的记录。
     *
     * @param limit 批量数量
     * @return 成功锁定的补偿记录列表
     */
    @Transactional(rollbackFor = Exception.class)
    public List<EventCompensation> lockAndFetch(int limit) {
        // 先查询待处理的记录
        List<EventCompensation> pendingList = fetchPendingCompensations(limit);
        if (pendingList.isEmpty()) {
            return pendingList;
        }

        // 逐条尝试锁定
        List<EventCompensation> lockedList = new ArrayList<>();
        for (EventCompensation compensation : pendingList) {
            if (tryLock(compensation.getId())) {
                lockedList.add(compensation);
            }
        }

        return lockedList;
    }

    /**
     * 截断错误信息，避免超长
     */
    private String truncateError(String errorMsg) {
        if (errorMsg == null) {
            return null;
        }
        return errorMsg.length() > 1000 ? errorMsg.substring(0, 1000) : errorMsg;
    }
}
