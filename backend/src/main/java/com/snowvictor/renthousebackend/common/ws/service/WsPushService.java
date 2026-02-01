package com.snowvictor.renthousebackend.common.ws.service;

public interface WsPushService {
    void pushToUser(Long userId, Object payload);
}
