package com.snowvictor.renthousebackend.modules.house.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.common.validation.UpdateGroup;
import com.snowvictor.renthousebackend.modules.house.dto.HouseLandlordPageQueryDTO;
import com.snowvictor.renthousebackend.modules.house.dto.HousePageQueryDTO;
import com.snowvictor.renthousebackend.modules.house.dto.HousePublishDTO;
import com.snowvictor.renthousebackend.modules.house.dto.HouseUpdateDTO;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import com.snowvictor.renthousebackend.modules.house.vo.HouseDetailVO;
import com.snowvictor.renthousebackend.modules.house.vo.HousePageVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.constraints.NotNull;

/**
 * <p>
 * H5房东端 - 房源管理控制器
 * 房东管理自己的房源相关接口
 * </p>
 *
 * @author MoYuan
 * @since 2026-01-16
 */
@Tag(name = "H5房东端-房源模块", description = "房东管理自己的房源相关接口")
@Validated
@RestController
@RequestMapping("/house/landlord")
@RequiredArgsConstructor
public class LandlordHouseController {

    private final HouseService houseService;

    @Operation(summary = "房东房源列表", description = "房东查看自己的房源列表，支持按状态筛选")
    @GetMapping("/page")
    public Result<IPage<HousePageVO>> pageHouse(HouseLandlordPageQueryDTO queryDTO) {
        IPage<HousePageVO> page = houseService.pageForLandlord(queryDTO);
        return Result.success(page);
    }

    @Operation(summary = "获取房源详情", description = "房东查看自己的房源详情")
    @GetMapping("/{id}")
    public Result<HouseDetailVO> getDetail(@PathVariable @NotNull Long id) {
        HouseDetailVO detail = houseService.getDetail(id);
        return Result.success(detail);
    }

    @Operation(summary = "上下架房源", description = "已发布→下架, 已下架→申请上架(需审核)")
    @PutMapping("/{id}/status")
    public Result<Void> toggleStatus(@PathVariable @NotNull Long id) {
        houseService.toggleStatus(id);
        return Result.success();
    }

    @Operation(summary = "删除房源", description = "房东删除自己的房源")
    @DeleteMapping("/{id}")
    public Result<Void> deleteHouse(@PathVariable @NotNull Long id) {
        houseService.deleteHouse(id);
        return Result.success();
    }

    @Operation(summary = "发布房源",description = "房东发布房源")
    @PostMapping("/publish")
    public Result<Void> publishHouse(@RequestBody @Valid HousePublishDTO housePublishDTO){
        houseService.publishHouse(housePublishDTO);
        return Result.success();
    }
    @Operation(summary = "编辑房源",description = "房东编辑自己的房源")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id,@Validated(UpdateGroup.class) @RequestBody HouseUpdateDTO houseUpdateDTO){
        houseService.updateHouse(id,houseUpdateDTO);
        return Result.success();
    }
}
