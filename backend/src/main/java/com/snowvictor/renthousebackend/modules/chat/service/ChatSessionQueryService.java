package com.snowvictor.renthousebackend.modules.chat.service;

public interface ChatSessionQueryService {

    /**
     * 获取用户聊天未读总数（仅查询）。
     *
     * @param userId 用户ID
     * @return 未读总数
     */
    long getUnreadCountByUserId(Long userId);
}
