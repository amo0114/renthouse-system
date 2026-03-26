package com.snowvictor.renthousebackend.common.notification;

/**
 * 消息持久化服务接口
 * 解耦 common 层对 modules 层的直接依赖
 *
 * <p>设计原则：
 * <ul>
 *   <li>common 层定义接口，不依赖具体实现</li>
 *   <li>modules 层提供实现，通过依赖注入提供</li>
 *   <li>使用 DTO 传输数据，避免暴露 modules 层实体</li>
 * </ul>
 *
 * @author MoYuan
 * @since 2026-03-25
 */
public interface MessagePersistenceService {

    /**
     * 保存消息
     *
     * @param message 消息实体
     * @return 消息ID，保存失败返回 null
     */
    Long saveMessage(MessageEntity message);

    /**
     * 检查消息是否存在（用于去重）
     *
     * @param userId 用户ID
     * @param bizType 业务类型
     * @param bizId 业务ID
     * @return 是否存在
     */
    boolean existsMessage(Long userId, String bizType, Long bizId);
}
