package com.snowvictor.renthousebackend.modules.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.snowvictor.renthousebackend.modules.ai.entity.AiConversation;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AiConversationMapper extends BaseMapper<AiConversation> {
}