package com.snowvictor.renthousebackend.modules.house.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snowvictor.renthousebackend.modules.house.entity.UserCollection;
import com.snowvictor.renthousebackend.modules.house.vo.FavoriteHouseVO;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * <p>
 * 用户收藏表 Mapper 接口
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Mapper
public interface UserCollectionMapper extends BaseMapper<UserCollection> {

    /**
     * 用户收藏房源
     * @param userId
     * @param houseId
     */
    void upsertFavorite(@Param("userId") Long userId, @Param("houseId") Long houseId);

    /**
     * 我的收藏分页查询
     * @param page
     * @param userId
     * @param keyword
     * @param availableStatus
     * @return
     */
    IPage<FavoriteHouseVO> selectFavoriteHousePage(Page<UserCollection> page, Long userId, String keyword, Integer availableStatus);

    /**
     * 用户收藏房源(插入或更新状态)
     * 幂等设计：只有当 is_deleted 从 1 变成 0 时才认为是“恢复收藏”
     * @param userId
     * @param houseId
     * @return 影响行数: 1=新增, 2=逻辑删除后恢复, 0=已收藏无变化
     */
    @Insert("INSERT INTO user_collection(user_id, house_id, create_time, is_deleted, update_time) " +
            "VALUES(#{userId}, #{houseId}, NOW(), 0, NOW()) " +
            "ON DUPLICATE KEY UPDATE " +
            "is_deleted = IF(is_deleted = 1, 0, is_deleted), " +
            "update_time = IF(is_deleted = 1, NOW(), update_time)")
    int insertOrUpdate(@Param("userId") Long userId, @Param("houseId") Long houseId);
}
