package com.snowvictor.renthousebackend.modules.house.service;

import com.snowvictor.renthousebackend.modules.house.vo.HomeStatsVO;

/**
 * H5首页统计服务
 */
public interface HomeStatsService {

    /**
     * 获取H5首页统计数据
     * @return 统计数据
     */
    HomeStatsVO getHomeStats();
}
