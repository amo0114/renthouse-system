package com.snowvictor.renthousebackend.modules.house.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import org.apache.ibatis.annotations.Mapper;

/**
 * <p>
 * 房源信息表 Mapper 接口
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Mapper
public interface HouseMapper extends BaseMapper<House> {

}
