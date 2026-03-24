package com.snowvictor.renthousebackend.modules.house.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.common.entity.CursorPageResult;
import com.snowvictor.renthousebackend.modules.admin.dto.AdminHousePageQueryDTO;
import com.snowvictor.renthousebackend.modules.house.dto.*;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.baomidou.mybatisplus.extension.service.IService;
import com.snowvictor.renthousebackend.modules.house.vo.HouseDetailVO;
import com.snowvictor.renthousebackend.modules.house.vo.HousePageVO;
import jakarta.validation.Valid;

import java.util.List;

/**
 * <p>
 * 房源信息表 服务类
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
public interface HouseService extends IService<House> {

    /**
     * H5用户端 - 房源列表分页查询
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
     * 房源审核
     *
     * @param id       房源ID
     * @param auditDTO 审核信息
     */
    void auditHouse(Long id, HouseAuditDTO auditDTO);

    /**
     * 管理员下架房源
     *
     * @param id            房源ID
     * @param offlineReason 下架原因
     */
    void offlineHouse(Long id, String offlineReason);

    /**
     * 房东上下架房源
     *
     * @param id 房源ID
     */
    void toggleStatus(Long id);

    /**
     * 删除房源(逻辑删除)
     *
     * @param id 房源ID
     */
    void deleteHouse(Long id);

    /**
     * 房东发布房源
     * @param housePublishDTO 发布房源信息
     */
    void publishHouse(@Valid HousePublishDTO housePublishDTO);

    /**
     * 房东编辑房源
     * @param id 房源id
     * @param houseUpdateDTO 更新数据
     */
    void updateHouse(Long id, HouseUpdateDTO houseUpdateDTO);

    /**
     * 获取附近房源（基于地理位置排序）
     * 使用内存计算距离，适合中小规模数据
     *
     * @param queryDTO 附近查询条件（包含用户经纬度）
     * @return 按距离排序的房源列表
     */
    List<HousePageVO> getNearbyHouses(NearbyHouseQueryDTO queryDTO);
}
