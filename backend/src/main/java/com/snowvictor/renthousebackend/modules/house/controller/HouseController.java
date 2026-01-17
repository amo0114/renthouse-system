package com.snowvictor.renthousebackend.modules.house.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.house.dto.HousePageQueryDTO;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import com.snowvictor.renthousebackend.modules.house.vo.HouseDetailVO;
import com.snowvictor.renthousebackend.modules.house.vo.HousePageVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.constraints.NotNull;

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

    @Operation(summary = "房源列表分页查询", description = "普通用户浏览房源列表，只能看到已发布的房源")
    @GetMapping("/page")
    public Result<IPage<HousePageVO>> pageHouse(HousePageQueryDTO queryDTO) {
        IPage<HousePageVO> page = houseService.pageForUser(queryDTO);
        return Result.success(page);
    }

    @Operation(summary = "获取房源详情", description = "获取房源详情信息")
    @GetMapping("/{id}")
    public Result<HouseDetailVO> getDetail(@PathVariable @NotNull Long id) {
        HouseDetailVO detail = houseService.getDetail(id);
        return Result.success(detail);
    }

}
