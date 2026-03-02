package com.snowvictor.renthousebackend.modules.message.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.snowvictor.renthousebackend.modules.message.entity.SysMessage;
import org.apache.ibatis.annotations.Mapper;

/**
 * <p>
 * 系统消息表 Mapper 接口
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Mapper
public interface SysMessageMapper extends BaseMapper<SysMessage> {

}
