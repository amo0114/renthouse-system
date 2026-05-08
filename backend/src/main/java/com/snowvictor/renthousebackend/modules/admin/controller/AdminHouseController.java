package com.snowvictor.renthousebackend.modules.admin.controller;

import com.snowvictor.renthousebackend.common.annotation.OperLog;
import com.snowvictor.renthousebackend.modules.admin.dto.AdminHousePageQueryDTO;
import com.snowvictor.renthousebackend.modules.house.dto.HouseOfflineDTO;
import com.snowvictor.renthousebackend.modules.house.enums.HouseStatusEnum;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.house.dto.HouseAuditDTO;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import com.snowvictor.renthousebackend.modules.house.vo.HousePageVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * @Author: MoYuan
 * @Date: 2026/1/5
 * @Description: 管理端房源模块
 */
@Tag(name = "房源管理")
@RestController
@RequestMapping("/admin/house")
@RequiredArgsConstructor
@Slf4j
public class AdminHouseController {

    private final HouseService houseService;

    @Operation(summary = "房源列表分页", description = "管理员查看所有房源列表，支持按状态、房东筛选")
    @GetMapping("/page")
    public Result<IPage<HousePageVO>> pageHouse(AdminHousePageQueryDTO queryDTO) {
        IPage<HousePageVO> page = houseService.pageForAdmin(queryDTO);
        return Result.success(page);
    }

    @Operation(summary = "待审核房源列表", description = "获取所有待审核的房源列表")
    @GetMapping("/pending")
    public Result<IPage<HousePageVO>> getPendingList(AdminHousePageQueryDTO queryDTO) {
        // 强制设置状态为待审核(status=0)
        queryDTO.setStatus(HouseStatusEnum.AUDITING.getCode());
        IPage<HousePageVO> page = houseService.pageForAdmin(queryDTO);
        return Result.success(page);
    }

    @Operation(summary = "审核房源", description = "管理员审核房源(通过或拒绝)")
    @PutMapping("/{id}/audit")
    @OperLog(module = "房源管理", operation = "审核房源")
    public Result<Void> auditHouse(@PathVariable @NotNull Long id, @RequestBody @Valid HouseAuditDTO auditDTO) {
        houseService.auditHouse(id, auditDTO);
        return Result.success();
    }

    @Operation(summary = "下架房源", description = "管理员强制下架已发布的房源")
    @PutMapping("/{id}/offline")
    @OperLog(module = "房源管理", operation = "下架房源")
    public Result<Void> offlineHouse(
            @PathVariable @NotNull(message = "房源ID不能为空") Long id,
            @Valid @RequestBody HouseOfflineDTO dto) {
        houseService.offlineHouse(id, dto.getOfflineReason());
        return Result.success();
    }

    @Operation(summary = "删除房源", description = "管理员删除房源")
    @DeleteMapping("/{id}")
    @OperLog(module = "房源管理", operation = "删除房源")
    public Result<Void> deleteHouse(@PathVariable @NotNull(message = "房源ID不能为空") Long id) {
        houseService.deleteHouse(id);
        return Result.success();
    }
}
