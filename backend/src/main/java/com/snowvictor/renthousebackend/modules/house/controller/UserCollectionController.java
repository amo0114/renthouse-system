package com.snowvictor.renthousebackend.modules.house.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import com.snowvictor.renthousebackend.modules.house.dto.FavoritePageDTO;
import com.snowvictor.renthousebackend.modules.house.service.UserCollectionService;
import com.snowvictor.renthousebackend.modules.house.vo.FavoriteHouseVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * <p>
 * 用户收藏表 前端控制器
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Tag(name = "用户收藏模块", description = "用户收藏相关接口")
@RestController
@RequestMapping("/favorites")
@RequiredArgsConstructor
@Slf4j
public class UserCollectionController {

    private final UserCollectionService userCollectionService;

    @Operation(summary = "我的收藏分页查询", description = "用户查看我的收藏列表，支持关键词搜索和状态筛选")
    @GetMapping("/page")
    public Result<IPage<FavoriteHouseVO>> pageFavorite(@Valid FavoritePageDTO favoritePageDTO) {
        Long userId = UserContext.getRequiredUserId();
        IPage<FavoriteHouseVO> page = userCollectionService.pageFavorite(userId, favoritePageDTO);
        return Result.success(page);
    }

    @Operation(summary = "查询收藏状态", description = "查询用户是否已收藏某房源")
    @GetMapping("/status/{houseId}")
    public Result<Boolean> getFavoriteStatus(@PathVariable Long houseId) {
        Long userId = UserContext.getRequiredUserId();
        boolean favorited = userCollectionService.isFavorited(userId, houseId);
        return Result.success(favorited);
    }

    @Operation(summary = "批量查询收藏状态", description = "批量查询用户是否已收藏多个房源，避免N+1查询")
    @PostMapping("/status/batch")
    public Result<Map<Long, Boolean>> batchGetFavoriteStatus(@RequestBody List<Long> houseIds) {
        Long userId = UserContext.getUserId();
        Map<Long, Boolean> statusMap = userCollectionService.batchGetFavoriteStatus(userId, houseIds);
        return Result.success(statusMap);
    }

    @Operation(summary = "收藏房源", description = "用户收藏房源(幂等操作，重复收藏不会报错)")
    @PostMapping("/{houseId}")
    public Result<Void> addFavorite(@PathVariable Long houseId) {
        Long userId = UserContext.getRequiredUserId();
        log.info("当前操作收藏用户id:{}",userId);
        userCollectionService.addFavorite(userId, houseId);
        return Result.success();
    }

    @Operation(summary = "取消收藏", description = "用户取消收藏房源")
    @DeleteMapping("/{houseId}")
    public Result<Void> removeFavorite(@PathVariable Long houseId) {
        Long userId = UserContext.getRequiredUserId();
        userCollectionService.removeFavorite(userId, houseId);
        return Result.success();
    }
}
