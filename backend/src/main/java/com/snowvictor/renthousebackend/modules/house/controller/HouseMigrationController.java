package com.snowvictor.renthousebackend.modules.house.controller;

import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.house.service.HouseAdcodeMigrationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 房源数据迁移控制器
 * 用于管理员手动触发历史数据迁移
 *
 * @author MoYuan
 * @date 2026/02/21
 */
@Tag(name = "房源数据迁移")
@RestController
@RequestMapping("/house/migration")
@RequiredArgsConstructor
@Profile({"dev", "test"}) // 仅在开发和测试环境可用
public class HouseMigrationController {

    private final HouseAdcodeMigrationService migrationService;

    @Operation(summary = "迁移房源 adcode", description = "批量回填历史房源的 city_adcode 和 district_adcode")
    @PostMapping("/adcode")
    public Result<Map<String, Object>> migrateAdcode(
            @Parameter(description = "每批处理数量，默认100，范围1-500") @RequestParam(defaultValue = "100") Integer batchSize) {

        // 边界控制：限制 batchSize 范围
        int validBatchSize = Math.max(1, Math.min(500, batchSize));

        int processed = migrationService.migrateAdcode(validBatchSize);
        long pending = migrationService.countPendingMigration();

        Map<String, Object> result = new HashMap<>();
        result.put("processed", processed);
        result.put("pending", pending);

        return Result.success(result);
    }

    @Operation(summary = "查询待迁移数量", description = "查询待迁移 adcode 的房源数量")
    @GetMapping("/adcode/pending")
    public Result<Long> countPending() {
        return Result.success(migrationService.countPendingMigration());
    }
}
