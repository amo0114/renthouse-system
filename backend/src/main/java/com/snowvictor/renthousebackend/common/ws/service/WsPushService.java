package com.snowvictor.renthousebackend.common.ws.service;

public interface WsPushService {
    void pushToUser(Long userId, Object payload);

    boolean pushToUser(Long userId, String type, Object payload);

    void pushToUserOrThrow(Long userId, String type, Object payload);
}
