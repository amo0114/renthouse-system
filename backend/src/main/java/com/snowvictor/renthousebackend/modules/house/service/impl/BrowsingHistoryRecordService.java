package com.snowvictor.renthousebackend.modules.house.service.impl;

import com.snowvictor.renthousebackend.modules.house.service.BrowsingHistoryService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class BrowsingHistoryRecordService {


    private final BrowsingHistoryService browsingHistoryService;

    @Async("bizAsyncExecutor")
    public void record(Long userId, Long houseId) {
        try {
            browsingHistoryService.upsert(userId, houseId);
        } catch (Exception e) {
            log.info("异步写入浏览历史失败 userId={}, houseId={}", userId, houseId, e);
        }
    }
}
