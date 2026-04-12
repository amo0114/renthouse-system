package com.snowvictor.renthousebackend.modules.house.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.snowvictor.renthousebackend.modules.house.entity.House;

/**
 * 房源信息表 服务类
 *
 * <p>重构说明：
 * <ul>
 *   <li>接口继承 HouseQueryService 和 HouseCommandService，遵循 CQRS 模式</li>
 *   <li>保持向后兼容，现有调用方无需修改</li>
 *   <li>同时继承 IService 提供基础 CRUD 能力</li>
 * </ul>
 *
 * <p>推荐使用方式：
 * <ul>
 *   <li>查询场景：注入 HouseQueryService</li>
 *   <li>命令场景：注入 HouseCommandService</li>
 *   <li>基础 CRUD：注入 HouseService</li>
 * </ul>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
public interface HouseService extends IService<House>, HouseQueryService, HouseCommandService {
    // 组合接口，保持向后兼容
    // 所有方法已在 HouseQueryService 和 HouseCommandService 中定义
}
