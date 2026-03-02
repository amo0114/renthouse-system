package com.snowvictor.renthousebackend.modules.house.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.snowvictor.renthousebackend.modules.house.entity.HouseComment;
import org.apache.ibatis.annotations.Mapper;

/**
 * <p>
 * 房源评价表 Mapper 接口
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Mapper
public interface HouseCommentMapper extends BaseMapper<HouseComment> {

}
