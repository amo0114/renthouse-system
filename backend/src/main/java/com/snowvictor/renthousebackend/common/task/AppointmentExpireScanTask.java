package com.snowvictor.renthousebackend.common.task;

import com.snowvictor.renthousebackend.modules.appointment.service.AppointmentService;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 预约过期扫描任务
 * 兜底扫描：处理 MQ 消息丢失等情况导致的过期预约未被处理的问题
 *
 * <p>处理场景：
 * <ul>
 *   <li>待确认 + 预约开始时间已过 -> 自动取消</li>
 *   <li>已确认 + 预约结束时间已过 -> 标记爽约</li>
 * </ul>
 *
 * <p>建议 cron：
 *
 * @author MoYuan
 * @date 2026/02/21
 * @see com.snowvictor.renthousebackend.common.listener.AppointmentTimeoutConsumer
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AppointmentExpireScanTask {

    private final AppointmentService appointmentService;

    /**
     * 预约过期兜底扫描
     * 批量处理过期预约，防止 MQ 消息丢失导致的数据不一致
     */
    @XxlJob("appointmentExpireScanTask")
    public void scan() {
        int batchSize = 200;
        int total = 0;

        // 循环处理直到没有过期数据
        while (true) {
            int affected = appointmentService.markExpiredAppointmentsBatch(batchSize);
            if (affected <= 0) {
                break;
            }
            total += affected;
            // 防止一次跑太久，单次最多处理 5000 条
            if (total >= 5000) {
                break;
            }
        }

        XxlJobHelper.log("appointmentExpireScanTask done, totalProcessed={}", total);
        log.info("[APPOINTMENT-EXPIRE-JOB] done, totalProcessed={}", total);
    }
}
