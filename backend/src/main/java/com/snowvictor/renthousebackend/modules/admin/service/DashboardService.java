// 包路径：com.snowvictor.renthousebackend.modules.admin.service
package com.snowvictor.renthousebackend.modules.admin.service;

import com.snowvictor.renthousebackend.modules.admin.vo.DashboardOverviewVO;
import com.snowvictor.renthousebackend.modules.admin.vo.DashboardPendingHouseVO;
import com.snowvictor.renthousebackend.modules.admin.vo.DashboardRecentRepairVO;
import com.snowvictor.renthousebackend.modules.admin.vo.DashboardTrendVO;

/**
 * @Author: MoYuan
 * @Date: 2026/1/27
 * @Description: 管理端数据看板服务接口
 */
public interface DashboardService {

    /**
     * 获取后台首页整体统计概览数据
     */
    DashboardOverviewVO getStatistics();

    /**
     * 获取近 N 天新增趋势数据
     * @param type 天数，默认7
     */
    DashboardTrendVO getRecentTrend(String type);

    /**
     * 获取最新待审核房源列表（默认最新5条）
     */
    DashboardPendingHouseVO getPendingHouses();

    /**
     * 获取最新报修请求列表（默认最新5条）
     */
    DashboardRecentRepairVO getRecentRepairs();
}