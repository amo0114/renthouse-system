package com.snowvictor.renthousebackend.modules.house.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import com.snowvictor.renthousebackend.modules.house.dto.BrowsingHistoryPageDTO;
import com.snowvictor.renthousebackend.modules.house.service.BrowsingHistoryService;
import com.snowvictor.renthousebackend.modules.house.vo.BrowsingHistoryVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 浏览记录表 前端控制器
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Tag(name = "浏览历史模块")
@RestController
@RequestMapping("/browsingHistory")
@RequiredArgsConstructor
public class BrowsingHistoryController {

    private final BrowsingHistoryService browsingHistoryService;

    @Operation(summary = "浏览历史分页", description = "用户浏览历史分页查询(按房源聚合，最新浏览在前)")
    @GetMapping("/page")
    public Result<IPage<BrowsingHistoryVO>> pageHistory(@Valid BrowsingHistoryPageDTO dto) {
        Long userId = UserContext.getRequiredUserId();
        IPage<BrowsingHistoryVO> page = browsingHistoryService.pageHistory(userId, dto);
        return Result.success(page);
    }

    @Operation(summary = "删除单条浏览记录")
    @DeleteMapping("/{houseId}")
    public Result<Void> deleteHistory(@PathVariable Long houseId) {
        Long userId = UserContext.getRequiredUserId();
        browsingHistoryService.deleteHistory(userId, houseId);
        return Result.success();
    }

    @Operation(summary = "清空浏览记录")
    @DeleteMapping("/clear")
    public Result<Void> clearHistory() {
        Long userId = UserContext.getRequiredUserId();
        browsingHistoryService.clearHistory(userId);
        return Result.success();
    }

}
