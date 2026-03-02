package com.snowvictor.renthousebackend.modules.chat.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.snowvictor.renthousebackend.modules.chat.dto.ReadSessionDTO;
import com.snowvictor.renthousebackend.modules.chat.entity.ChatMessage;
import com.snowvictor.renthousebackend.modules.chat.vo.ChatMessagePageVO;
import com.snowvictor.renthousebackend.modules.chat.vo.SendMessageVO;
import com.snowvictor.renthousebackend.modules.chat.dto.SendMessageDTO;
import com.snowvictor.renthousebackend.modules.chat.vo.ChatMessageItemVO;

import java.util.List;

public interface ChatMessageService extends IService<ChatMessage> {

    /**
     * 发送聊天消息，落库并更新会话快照与未读数。
     *
     * @param dto 发送消息请求
     * @return 发送结果
     */
    SendMessageVO send(SendMessageDTO dto);

    /**
     * 游标分页查询会话消息列表（时间正序）。
     *
     * @param sessionId 会话ID
     * @param cursorId 游标消息ID
     * @param size 每页条数
     * @return 消息分页结果
     */
    ChatMessagePageVO page(Long sessionId, Long cursorId, Integer size);

    /**
     * 将指定会话消息标记为已读并清空未读数。
     *
     * @param dto 会话已读请求
     */
    void readSession(ReadSessionDTO dto);

    /**
     * 拉取未读且未投递的消息（离线补发）。
     *
     * @param userId 接收人ID
     * @param limit 返回上限
     * @return 未读消息列表
     */
    List<ChatMessageItemVO> listUnreadForUser(Long userId, int limit);

    /**
     * 标记消息为已投递。
     *
     * @param messageIds 消息ID列表
     */
    void markDelivered(List<Long> messageIds);

}
