package com.snowvictor.renthousebackend.modules.message.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snowvictor.renthousebackend.common.entity.PageQuery;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import com.snowvictor.renthousebackend.modules.message.entity.SysMessage;
import com.snowvictor.renthousebackend.modules.message.mapper.SysMessageMapper;
import com.snowvictor.renthousebackend.modules.message.service.SysMessageService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 系统消息表 服务实现类
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Service
public class SysMessageServiceImpl extends ServiceImpl<SysMessageMapper, SysMessage> implements SysMessageService {

    @Override
    public Page<SysMessage> myPage(PageQuery pageQuery) {
        Long userId = UserContext.getRequiredUserId();
        return this.lambdaQuery()
                .eq(SysMessage::getUserId, userId)
                .orderByDesc(SysMessage::getCreateTime)
                .page(pageQuery.toPage());
    }

    @Override
    public void markRead(Long id) {
        Long userId = UserContext.getRequiredUserId();
        // 只能标记自己的消息
        this.lambdaUpdate()
                .eq(SysMessage::getId, id)
                .eq(SysMessage::getUserId, userId)
                .set(SysMessage::getIsRead, 1)
                .update();
    }

    @Override
    public void markAllRead() {
        Long userId = UserContext.getRequiredUserId();
        this.lambdaUpdate()
                .eq(SysMessage::getUserId, userId)
                .set(SysMessage::getIsRead, 1)
                .update();
    }
}
