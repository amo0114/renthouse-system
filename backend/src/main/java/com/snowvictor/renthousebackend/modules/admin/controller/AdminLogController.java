package com.snowvictor.renthousebackend.modules.admin.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.common.annotation.OperLog;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.system.dto.SysLogQueryDTO;
import com.snowvictor.renthousebackend.modules.system.service.SysLogService;
import com.snowvictor.renthousebackend.modules.system.vo.SysLogVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 管理端-操作日志
 *
 * @author MoYuan
 */
@RestController
@RequestMapping("/admin/log")
@RequiredArgsConstructor
@Tag(name = "管理端-操作日志")
@SaCheckRole("ADMIN")
public class AdminLogController {

    private final SysLogService sysLogService;

    @Operation(summary = "日志分页查询")
    @GetMapping("/page")
    public Result<IPage<SysLogVO>> page(SysLogQueryDTO dto) {
        return Result.success(sysLogService.queryPage(dto));
    }

    @Operation(summary = "日志详情")
    @GetMapping("/{id}")
    public Result<SysLogVO> detail(@PathVariable Long id) {
        return Result.success(sysLogService.getDetail(id));
    }

    @Operation(summary = "清空日志")
    @DeleteMapping("/clear")
    @OperLog(module = "系统管理", operation = "清空操作日志")
    public Result<Void> clear(@RequestBody Map<String, Integer> body) {
        Integer days = body.get("days");
        sysLogService.clearLog(days);
        return Result.success();
    }
}
