package com.snowvictor.renthousebackend.modules.house.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.modules.house.dto.FavoritePageDTO;
import com.snowvictor.renthousebackend.modules.house.entity.UserCollection;
import com.baomidou.mybatisplus.extension.service.IService;
import com.snowvictor.renthousebackend.modules.house.vo.FavoriteHouseVO;

import java.util.List;
import java.util.Map;

/**
 * <p>
 * 用户收藏表 服务类
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
public interface UserCollectionService extends IService<UserCollection> {

    /**
     * 用户是否收藏某房源
     * @param userId 用户id
     * @param houseId 房源id
     * @return true-已收藏 false-未收藏
     */
    boolean isFavorited(Long userId, Long houseId);

    /**
     * 批量查询用户是否收藏多个房源
     * @param userId 用户id
     * @param houseIds 房源id列表
     * @return Map<houseId, isFavorited>
     */
    Map<Long, Boolean> batchGetFavoriteStatus(Long userId, List<Long> houseIds);

    /**
     * 用户收藏房源
     * @param userId 用户id
     * @param houseId 房源id
     */
    void addFavorite(Long userId, Long houseId);

    /**
     * 取消收藏房源
     * @param userId 用户id
     * @param houseId 房源id
     */
    void removeFavorite(Long userId, Long houseId);

    /**
     * 我的收藏分页查询
     * @param userId 用户id
     * @param favoritePageDTO 分页查询参数
     * @return 收藏房源分页列表
     */
    IPage<FavoriteHouseVO> pageFavorite(Long userId, FavoritePageDTO favoritePageDTO);
}
