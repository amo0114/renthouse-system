package com.snowvictor.renthousebackend.modules.bill.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.modules.bill.vo.IncomeMonthlyVO;
import com.snowvictor.renthousebackend.modules.bill.vo.IncomeOverviewVO;
import com.snowvictor.renthousebackend.modules.bill.vo.IncomeRecordVO;
import com.snowvictor.renthousebackend.modules.bill.vo.IncomeTrendVO;

/**
 * 收入服务接口
 */
public interface IncomeService {

    /**
     * 获取房东收入概览
     * @param landlordId 房东ID
     * @return 收入概览
     */
    IncomeOverviewVO getLandlordOverview(Long landlordId);

    /**
     * 获取房东收入明细列表
     * @param landlordId 房东ID
     * @param pageNo 页码
     * @param pageSize 每页大小
     * @return 收入明细分页
     */
    IPage<IncomeRecordVO> getLandlordRecords(Long landlordId, Integer pageNo, Integer pageSize);

    /**
     * 获取房东月度收入统计
     * @param landlordId 房东ID
     * @param year 年份
     * @return 月度统计列表
     */
    java.util.List<IncomeMonthlyVO> getLandlordMonthlyStats(Long landlordId, Integer year);

    /**
     * 获取房东收入趋势
     * @param landlordId 房东ID
     * @param days 统计天数（7或30）
     * @return 收入趋势
     */
    IncomeTrendVO getLandlordTrend(Long landlordId, Integer days);

    /**
     * 获取平台收入概览
     * @return 平台收入概览
     */
    IncomeOverviewVO getPlatformOverview();

    /**
     * 获取平台收入趋势
     * @param days 统计天数
     * @return 收入趋势
     */
    IncomeTrendVO getPlatformTrend(Integer days);
}
