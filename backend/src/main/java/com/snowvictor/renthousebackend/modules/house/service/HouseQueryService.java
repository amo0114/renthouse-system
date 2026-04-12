package com.snowvictor.renthousebackend.modules.house.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.common.entity.CursorPageResult;
import com.snowvictor.renthousebackend.modules.admin.dto.AdminHousePageQueryDTO;
import com.snowvictor.renthousebackend.modules.house.dto.HouseLandlordPageQueryDTO;
import com.snowvictor.renthousebackend.modules.house.dto.HouseUserCursorQueryDTO;
import com.snowvictor.renthousebackend.modules.house.dto.NearbyHouseQueryDTO;
import com.snowvictor.renthousebackend.modules.house.vo.HouseDetailVO;
import com.snowvictor.renthousebackend.modules.house.vo.HousePageVO;

import java.util.List;

/**
 * 房源查询服务接口
 *
 * <p>遵循 CQRS 模式，仅包含查询操作：
 * <ul>
 *   <li>用户端查询</li>
 *   <li>房东端查询</li>
 *   <li>管理端查询</li>
 *   <li>详情查询</li>
 *   <li>附近房源查询</li>
 * </ul>
 *
 * <p>重构说明：
 * <ul>
 *   <li>从 HouseService 中分离查询职责</li>
 *   <li>查询操作不修改数据，可优化缓存策略</li>
 *   <li>与 HouseCommandService 配合使用</li>
 * </ul>
 *
 * @author MoYuan
 * @since 2026-03-25
 */
public interface HouseQueryService {

    /**
     * H5用户端 - 房源列表分页查询（游标分页）
     * 只查询已发布的房源，供普通用户浏览
     *
     * @param queryDTO 分页查询条件
     * @return 分页结果
     */
    CursorPageResult<HousePageVO> pageForUserCursor(HouseUserCursorQueryDTO queryDTO);

    /**
     * H5房东端 - 房东房源列表分页查询
     * 只查询当前房东自己的房源，支持所有状态
     *
     * @param queryDTO 分页查询条件
     * @return 分页结果
     */
    IPage<HousePageVO> pageForLandlord(HouseLandlordPageQueryDTO queryDTO);

    /**
     * 管理端 - 房源列表分页查询
     * 管理员查询所有房源，支持按状态、房东筛选
     *
     * @param queryDTO 分页查询条件
     * @return 分页结果
     */
    IPage<HousePageVO> pageForAdmin(AdminHousePageQueryDTO queryDTO);

    /**
     * 获取房源详情
     *
     * @param id 房源ID
     * @return 房源详情
     */
    HouseDetailVO getDetail(Long id);

    /**
     * 获取附近房源（基于地理位置排序）
     * 使用内存计算距离，适合中小规模数据
     *
     * @param queryDTO 附近查询条件（包含用户经纬度）
     * @return 按距离排序的房源列表
     */
    List<HousePageVO> getNearbyHouses(NearbyHouseQueryDTO queryDTO);
}
