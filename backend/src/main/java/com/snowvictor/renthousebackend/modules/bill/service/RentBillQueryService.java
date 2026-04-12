package com.snowvictor.renthousebackend.modules.bill.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.common.entity.PageQuery;
import com.snowvictor.renthousebackend.modules.bill.dto.AdminBillPageQueryDTO;
import com.snowvictor.renthousebackend.modules.bill.vo.AdminBillPageVO;
import com.snowvictor.renthousebackend.modules.bill.vo.RentBillPageVO;

/**
 * 账单查询服务接口
 *
 * <p>遵循 CQRS 模式，仅包含查询操作：
 * <ul>
 *   <li>租客账单分页查询</li>
 *   <li>房东账单分页查询</li>
 *   <li>管理端账单分页查询</li>
 *   <li>管理端账单详情</li>
 * </ul>
 *
 * @author MoYuan
 * @since 2026-04-04
 */
public interface RentBillQueryService {

    /**
     * 分页查询账单（租客视角）
     *
     * @param pageQuery   分页参数
     * @param status      状态
     * @param agreementId 合同ID
     * @param houseId     房源ID
     * @return 分页结果
     */
    IPage<RentBillPageVO> queryBillPage(PageQuery pageQuery, Integer status, Long agreementId, Long houseId);

    /**
     * 分页查询账单（房东视角）
     *
     * @param pageQuery   分页参数
     * @param status      状态
     * @param agreementId 合同ID
     * @param houseId     房源ID
     * @return 分页结果
     */
    IPage<RentBillPageVO> queryLandlordBillPage(PageQuery pageQuery, Integer status, Long agreementId, Long houseId);

    /**
     * 管理端分页查询账单
     *
     * @param dto 查询参数
     * @return 分页结果
     */
    IPage<AdminBillPageVO> adminPage(AdminBillPageQueryDTO dto);

    /**
     * 管理端账单详情
     *
     * @param id 账单ID
     * @return 账单详情
     */
    AdminBillPageVO adminDetail(Long id);
}
