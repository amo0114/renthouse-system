package com.snowvictor.renthousebackend.modules.repair.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import com.snowvictor.renthousebackend.common.entity.PageQuery;
import com.snowvictor.renthousebackend.modules.repair.dto.RepairCompleteDTO;
import com.snowvictor.renthousebackend.modules.repair.dto.RepairOrderDTO;
import com.snowvictor.renthousebackend.modules.repair.dto.RepairRejectDTO;
import com.snowvictor.renthousebackend.modules.repair.entity.RepairOrder;
import com.snowvictor.renthousebackend.modules.repair.vo.RepairOrderVO;

/**
 * <p>
 * 报修工单表 服务类
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
public interface RepairOrderService extends IService<RepairOrder> {

    /**
     * 提交报修
     */
    void submit(RepairOrderDTO dto);

    /**
     * 租客分页查询
     */
    IPage<RepairOrderVO> queryMyPage(PageQuery pageQuery, Integer status);

    /**
     * 房东分页查询
     */
    IPage<RepairOrderVO> queryLandlordPage(PageQuery pageQuery, Integer status);

    /**
     * 受理报修 (房东)
     */
    void handleOrder(Long id);

    /**
     * 完成报修并结算 (房东)
     */
    void completeOrder(Long id, RepairCompleteDTO dto);

    /**
     * 拒绝报修 (房东)
     */
    void rejectOrder(Long id, RepairRejectDTO dto);

    /**
     * 取消报修 (租客)
     */
    void cancelOrder(Long id);

    /**
     * 评价 (租客)
     */
    void rateOrder(Long id, Byte score);

    /**
     * 管理员分页查询所有报修
     */
    IPage<RepairOrderVO> queryAdminPage(PageQuery pageQuery, Integer status, Byte type, String orderNo);
}
