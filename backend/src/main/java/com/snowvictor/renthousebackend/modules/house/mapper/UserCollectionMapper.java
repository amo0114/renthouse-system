package com.snowvictor.renthousebackend.modules.house.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.snowvictor.renthousebackend.modules.house.entity.UserCollection;
import org.apache.ibatis.annotations.Mapper;

/**
 * <p>
 * 用户收藏表 Mapper 接口
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Mapper
public interface UserCollectionMapper extends BaseMapper<UserCollection> {

}
