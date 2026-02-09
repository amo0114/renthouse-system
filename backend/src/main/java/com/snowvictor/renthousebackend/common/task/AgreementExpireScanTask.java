package com.snowvictor.renthousebackend.common.task;

import com.snowvictor.renthousebackend.modules.agreement.service.AgreementService;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * @Author: MoYuan
 * @Date: 2026/2/8
 * @Description: TODO
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AgreementExpireScanTask {

    private final AgreementService agreementService;

    /**
     * 兜底扫描：超时未签合同作废
     *
            */
    //建议 cron：0 */10 * * * ?
    @XxlJob("agreementExpireScanTask")
    public void scan(){
         int batchSize = 200;
         int total = 0;
         while(true){
             int affected = agreementService.voidExpiredAgreementsBatch(batchSize, "签约超时自动作废(XXL-JOB)");
             if (affected <= 0) break;
             total += affected;
             // 防止一次跑太久
             if (total >= 5000) break;
         }
        XxlJobHelper.log("agreementExpireScanTask done, totalVoided={}", total);
        log.info("[AGREEMENT-EXPIRE-JOB] done, totalVoided={}", total);
    }
}
