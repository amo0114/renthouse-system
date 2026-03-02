package com.snowvictor.renthousebackend.modules.house.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.modules.house.dto.BrowsingHistoryPageDTO;
import com.snowvictor.renthousebackend.modules.house.entity.BrowsingHistory;
import com.baomidou.mybatisplus.extension.service.IService;
import com.snowvictor.renthousebackend.modules.house.vo.BrowsingHistoryVO;

/**
 * <p>
 * 浏览记录表 服务类
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
public interface BrowsingHistoryService extends IService<BrowsingHistory> {

    /**
     * 浏览历史记录
     * @param userId 用户id
     * @param houseId 房源id
     */
    void upsert(Long userId, Long houseId);

    /**
     * 浏览历史分页查询
     * @param userId 当前用户ID
     * @param dto 查询参数
     * @return 分页结果
     */
    IPage<BrowsingHistoryVO> pageHistory(Long userId, BrowsingHistoryPageDTO dto);

    /**
     * 删除单条浏览记录
     * @param userId 用户ID
     * @param houseId 房源ID
     */
    void deleteHistory(Long userId, Long houseId);

    /**
     * 清空当前用户的浏览记录
     * @param userId 用户ID
     */
    void clearHistory(Long userId);
}
