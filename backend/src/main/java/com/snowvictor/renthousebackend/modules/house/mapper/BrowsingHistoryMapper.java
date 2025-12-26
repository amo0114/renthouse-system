package com.snowvictor.renthousebackend.modules.house.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.snowvictor.renthousebackend.modules.house.entity.BrowsingHistory;
import org.apache.ibatis.annotations.Mapper;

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

}
