package com.snowvictor.renthousebackend.modules.house.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.snowvictor.renthousebackend.modules.house.entity.BrowsingHistory;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snowvictor.renthousebackend.modules.house.vo.BrowsingHistoryVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * <p>
 * 浏览记录表 Mapper 接口
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Mapper
public interface BrowsingHistoryMapper extends BaseMapper<BrowsingHistory> {

    /**
     * 浏览历史新增/更新
     * @param id 主键id
     * @param userId 用户id
     * @param houseId 房源id
     */
    int upsert(@Param("id")Long id,@Param("userId") Long userId,@Param("houseId") Long houseId);

    /**
     * 分页查询浏览历史(按房源聚合)
     * @param page 分页对象
     * @param userId 用户ID
     * @return 历史列表
     */
    IPage<BrowsingHistoryVO> selectHistoryPage(Page<BrowsingHistory> page, @Param("userId") Long userId);
}
