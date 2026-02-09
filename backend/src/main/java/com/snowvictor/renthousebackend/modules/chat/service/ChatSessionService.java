package com.snowvictor.renthousebackend.modules.chat.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.snowvictor.renthousebackend.modules.chat.dto.DeleteSessionDTO;
import com.snowvictor.renthousebackend.modules.chat.entity.ChatSession;
import com.snowvictor.renthousebackend.modules.chat.vo.ChatSessionListVO;
import com.snowvictor.renthousebackend.modules.chat.vo.StartSessionVO;

public interface ChatSessionService extends IService<ChatSession> {

    /**
     * 模式B：按人唯一会话
     * 租客在某房源详情点击“联系房东”时：根据 houseId 找 landlordId，
     * 然后 tenantId+landlordId 获取或创建会话。
     */
    StartSessionVO startSession(Long houseId);

    /**
     * 获取当前用户会话列表（游标分页）。
     *
     * @param size 每页条数
     * @param cursorLastMsgId 游标消息ID
     * @return 会话列表分页
     */
    ChatSessionListVO listMySessions(Integer size, Long cursorLastMsgId, Long cursorSessionId, String roleType);

    /**
     * 隐藏会话并清空本侧未读数。
     *
     * @param dto 删除/隐藏会话请求
     */
    void hideSession(DeleteSessionDTO dto);

}
