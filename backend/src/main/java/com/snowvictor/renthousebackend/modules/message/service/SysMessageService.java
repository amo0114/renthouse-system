package com.snowvictor.renthousebackend.modules.message.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.snowvictor.renthousebackend.common.entity.PageQuery;
import com.snowvictor.renthousebackend.modules.message.entity.SysMessage;

/**
 * <p>
 * 系统消息表 服务类
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
public interface SysMessageService extends IService<SysMessage> {

    /**
     * 我的消息分页查询
     * @param pageQuery 分页参数
     * @return 消息列表
     */
    Page<SysMessage> myPage(PageQuery pageQuery);

    /**
     * 标记消息为已读
     * @param id 消息ID
     */
    void markRead(Long id);

    /**
     * 全部标记已读
     */
    void markAllRead();

    /**
     * 获取未读消息计数 (系统消息 + 聊天消息)
     */
    com.snowvictor.renthousebackend.modules.message.vo.UnreadCountVO getUnreadCount();
}
