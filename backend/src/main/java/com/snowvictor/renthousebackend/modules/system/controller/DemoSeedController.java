package com.snowvictor.renthousebackend.modules.system.controller;

import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.system.dto.DemoSeedRequest;
import com.snowvictor.renthousebackend.modules.system.service.DemoSeedService;
import com.snowvictor.renthousebackend.modules.system.vo.DemoSeedResultVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 演示数据 Seed 控制器（仅 admin 可用）
 * <p>路径前缀 /admin/demo 由 SaTokenConfig 强制 ADMIN 角色。
 *
 * @author MoYuan
 */
@Tag(name = "演示数据", description = "一键生成/清除演示用数据，仅管理员")
@RestController
@RequestMapping("/admin/demo")
@RequiredArgsConstructor
public class DemoSeedController {

    private final DemoSeedService demoSeedService;

    @Operation(summary = "执行 seed", description = "生成 5 个 demo 用户 + 10 套房源 + 6 预约 + 3 合同 + 9 账单 + 2 聊天会话")
    @PostMapping("/seed")
    public Result<DemoSeedResultVO> seed(@Valid @RequestBody DemoSeedRequest request) {
        return Result.success(demoSeedService.seed(request));
    }

    @Operation(summary = "清除 demo 数据", description = "按 demo_ 用户名前缀级联清除所有相关数据")
    @PostMapping("/clear")
    public Result<Map<String, Integer>> clear() {
        return Result.success(demoSeedService.clear());
    }

    @Operation(summary = "查看 demo 数据状态", description = "返回各实体的 demo 数据计数")
    @GetMapping("/status")
    public Result<Map<String, Integer>> status() {
        return Result.success(demoSeedService.status());
    }
}
