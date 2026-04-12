package com.snowvictor.renthousebackend.modules.house.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.common.entity.CursorPageResult;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.house.dto.HousePageQueryDTO;
import com.snowvictor.renthousebackend.modules.house.dto.HouseUserCursorQueryDTO;
import com.snowvictor.renthousebackend.modules.house.dto.NearbyHouseQueryDTO;
import com.snowvictor.renthousebackend.modules.house.service.HomeStatsService;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import com.snowvictor.renthousebackend.modules.house.vo.HomeStatsVO;
import com.snowvictor.renthousebackend.modules.house.vo.HouseDetailVO;
import com.snowvictor.renthousebackend.modules.house.vo.HousePageVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * <p>
 * H5用户端 - 房源前端控制器
 * 普通用户浏览房源相关接口
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Tag(name = "H5用户端-房源模块", description = "普通用户浏览房源相关接口")
@RestController
@RequestMapping("/house")
@RequiredArgsConstructor
public class HouseController {

    private final HouseService houseService;
    private final HomeStatsService homeStatsService;

    @Operation(summary = "房源列表分页查询", description = "普通用户浏览房源列表，只能看到已发布的房源")
    @GetMapping("/page")
    public Result<CursorPageResult<HousePageVO>> pageHouse(HouseUserCursorQueryDTO queryDTO) {
        CursorPageResult<HousePageVO> page = houseService.pageForUserCursor(queryDTO);
        return Result.success(page);
    }

    @Operation(summary = "获取房源详情", description = "获取房源详情信息")
    @GetMapping("/{id}")
    public Result<HouseDetailVO> getDetail(@PathVariable @NotNull Long id) {
        HouseDetailVO detail = houseService.getDetail(id);
        return Result.success(detail);
    }

    @Operation(summary = "获取首页统计数据", description = "获取H5首页统计数据：房源数量、好评率、响应时间、热门商圈")
    @GetMapping("/home-stats")
    public Result<HomeStatsVO> getHomeStats() {
        HomeStatsVO stats = homeStatsService.getHomeStats();
        return Result.success(stats);
    }

    @Operation(summary = "获取附近房源", description = "基于用户地理位置获取附近房源列表，按距离排序")
    @GetMapping("/nearby")
    public Result<List<HousePageVO>> getNearbyHouses(NearbyHouseQueryDTO queryDTO) {
        List<HousePageVO> houses = houseService.getNearbyHouses(queryDTO);
        return Result.success(houses);
    }

}
