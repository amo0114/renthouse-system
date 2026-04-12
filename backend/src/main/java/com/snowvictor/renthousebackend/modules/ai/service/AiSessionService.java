package com.snowvictor.renthousebackend.modules.ai.service;

import com.snowvictor.renthousebackend.modules.ai.vo.AiMessagePageVO;
import com.snowvictor.renthousebackend.modules.ai.vo.AiSessionCreateVO;
import com.snowvictor.renthousebackend.modules.ai.vo.AiSessionListVO;

public interface AiSessionService {

    AiSessionCreateVO createSession(Long userId);

    AiSessionListVO listSessions(Long userId, Integer page, Integer size);

    AiMessagePageVO pageMessages(Long userId, String sessionId, Integer page, Integer size);

    void updateTitle(Long userId, String sessionId, String title);

    void deleteSession(Long userId, String sessionId);

    void touchSession(Long userId, String sessionId, String question, String answer);
}
