package com.snowvictor.renthousebackend.common.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.snowvictor.renthousebackend.modules.agreement.entity.Agreement;
import com.snowvictor.renthousebackend.modules.agreement.enums.AgreementStatusEnum;
import com.snowvictor.renthousebackend.modules.agreement.event.AgreementExpiredEvent;
import com.snowvictor.renthousebackend.modules.agreement.mapper.AgreementMapper;
import com.snowvictor.renthousebackend.modules.agreement.service.AgreementService;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.house.enums.HouseStatusEnum;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 合同到期处理定时任务
 * 每日凌晨扫描到期合同，执行状态转换、房源联动、账单作废
 *
 * <p>处理逻辑：
 * <ol>
 *   <li>查询 status=EFFECTIVE 且 end_date < 当前日期 的合同</li>
 *   <li>更新合同状态为 EXPIRED</li>
 *   <li>若房源无其他生效合同，则恢复为 PUBLISHED</li>
 *   <li>作废该合同下未支付的租金账单（不含押金）</li>
 * </ol>
 *
 * <p>建议 cron：0 0 0 * * ?（每日 00:00 执行）
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AgreementExpireJob {

    private final AgreementMapper agreementMapper;
    private final AgreementService agreementService;
    private final HouseService houseService;
    private final RedissonClient redissonClient;
    private final PlatformTransactionManager transactionManager;
    private final ApplicationEventPublisher eventPublisher;

    private static final int BATCH_SIZE = 200;
    private static final int MAX_TOTAL = 5000;

    @XxlJob("agreementExpireJob")
    public void execute() {
        long startTime = System.currentTimeMillis();
        int totalProcessed = 0;
        int totalSuccess = 0;
        int totalFailed = 0;

        XxlJobHelper.log("========== 合同到期处理任务开始 ==========");

        while (totalProcessed < MAX_TOTAL) {
            List<Agreement> expiredAgreements = fetchExpiredAgreements(BATCH_SIZE);
            if (expiredAgreements.isEmpty()) {
                break;
            }

            for (Agreement agreement : expiredAgreements) {
                totalProcessed++;
                try {
                    processAgreementExpire(agreement);
                    totalSuccess++;
                } catch (Exception e) {
                    totalFailed++;
                    log.error("[AGREEMENT-EXPIRE-JOB] 处理合同到期失败: agreementId={}", agreement.getId(), e);
                    XxlJobHelper.log("[ERROR] 处理失败: agreementId={}, error={}", agreement.getId(), e.getMessage());
                }
            }

            if (expiredAgreements.size() < BATCH_SIZE) {
                break;
            }
        }

        long cost = System.currentTimeMillis() - startTime;
        XxlJobHelper.log("========== 合同到期处理任务完成，处理 {} 条，成功 {} 条，失败 {} 条，耗时 {} ms ==========",
                totalProcessed, totalSuccess, totalFailed, cost);
        log.info("[AGREEMENT-EXPIRE-JOB] done, processed={}, success={}, failed={}, cost={}ms",
                totalProcessed, totalSuccess, totalFailed, cost);
    }

    private List<Agreement> fetchExpiredAgreements(int limit) {
        LambdaQueryWrapper<Agreement> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Agreement::getStatus, AgreementStatusEnum.EFFECTIVE)
               .lt(Agreement::getEndDate, LocalDate.now())
               .last("LIMIT " + limit);
        return agreementMapper.selectList(wrapper);
    }

    public void processAgreementExpire(Agreement agreement) {
        Long houseId = agreement.getHouseId();
        RLock lock = redissonClient.getLock("lock:agreement:house:" + houseId);
        try {
            if (lock.tryLock(5, 10, TimeUnit.SECONDS)) {
                executeInTransaction(() -> processAgreementExpireInTransaction(agreement, houseId));
            } else {
                throw new RuntimeException("获取房源锁超时: houseId=" + houseId);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("获取房源锁被中断", e);
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    private void processAgreementExpireInTransaction(Agreement agreement, Long houseId) {
        boolean updated = agreementService.lambdaUpdate()
                .eq(Agreement::getId, agreement.getId())
                .eq(Agreement::getStatus, AgreementStatusEnum.EFFECTIVE)
                .set(Agreement::getStatus, AgreementStatusEnum.EXPIRED)
                .update();

        if (!updated) {
            log.warn("[AGREEMENT-EXPIRE-JOB] 合同状态已变更，跳过: agreementId={}", agreement.getId());
            return;
        }

        updateHouseStatusIfNeeded(houseId);

        // 发布合同到期事件，由事件监听器处理账单作废，解耦 AgreementService 与 RentBillService
        eventPublisher.publishEvent(new AgreementExpiredEvent(
                this,
                agreement.getId(),
                houseId,
                agreement.getTenantId(),
                agreement.getLandlordId()
        ));

        log.info("[AGREEMENT-EXPIRE-JOB] 合同到期处理完成: agreementId={}", agreement.getId());
    }

    private void updateHouseStatusIfNeeded(Long houseId) {
        House house = houseService.getById(houseId);
        if (house == null || house.getStatus() != HouseStatusEnum.RENTED) {
            return;
        }

        // 检查是否存在其他生效合同
        long activeCount = agreementService.lambdaQuery()
                .eq(Agreement::getHouseId, houseId)
                .eq(Agreement::getStatus, AgreementStatusEnum.EFFECTIVE)
                .count();

        if (activeCount == 0) {
            house.setStatus(HouseStatusEnum.PUBLISHED);
            houseService.updateById(house);
            log.info("[AGREEMENT-EXPIRE-JOB] 房源状态恢复为已发布: houseId={}", houseId);
        }
    }

    private void executeInTransaction(Runnable action) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> action.run());
    }
}
