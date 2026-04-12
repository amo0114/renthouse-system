package com.snowvictor.renthousebackend.common.notification;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.function.Consumer;

/**
 * 统一通知应用服务
 * 负责系统消息的创建、去重、事务后发布
 *
 * <p>重构说明：
 * <ul>
 *   <li>不再直接依赖 modules 层的 SysMessageService</li>
 *   <li>通过 MessagePersistenceService 接口解耦</li>
 *   <li>使用 MessageEntity DTO 传输数据</li>
 *   <li>便捷方法使用字符串类型而非枚举</li>
 * </ul>
 *
 * <p>解决问题：
 * <ul>
 *   <li>消息构造代码重复</li>
 *   <li>通知链路不一致（有的发MQ，有的不发）</li>
 *   <li>事务后发布逻辑分散</li>
 *   <li>common 层依赖 modules 层的架构问题</li>
 * </ul>
 *
 * @author MoYuan
 * @since 2026-03-25
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationAppService {

    private final MessagePersistenceService messagePersistenceService;

    /**
     * 创建并发送消息（带去重）
     *
     * @param request 消息请求
     * @param afterCommitAction 事务提交后的回调（如 MQ 发布）
     * @return 消息ID，如果去重则返回 null
     */
    public Long sendNotification(NotificationRequest request, Consumer<Long> afterCommitAction) {
        return sendNotification(request, afterCommitAction, true);
    }

    /**
     * 创建并发送消息
     *
     * @param request 消息请求
     * @param afterCommitAction 事务提交后的回调
     * @param checkDuplicate 是否检查重复
     * @return 消息ID
     */
    public Long sendNotification(NotificationRequest request, Consumer<Long> afterCommitAction, boolean checkDuplicate) {
        // 参数校验
        if (request == null || request.getReceiverId() == null || request.getBizId() == null) {
            log.warn("通知参数不完整，跳过发送: receiverId={}, bizId={}",
                    request != null ? request.getReceiverId() : null,
                    request != null ? request.getBizId() : null);
            return null;
        }

        // 去重检查
        if (checkDuplicate && request.getBizType() != null) {
            boolean existed = messagePersistenceService.existsMessage(
                    request.getReceiverId(),
                    request.getBizType(),
                    request.getBizId()
            );
            if (existed) {
                log.debug("消息已存在，跳过重复发送: userId={}, bizType={}, bizId={}",
                        request.getReceiverId(), request.getBizType(), request.getBizId());
                return null;
            }
        }

        // 创建消息实体
        MessageEntity message = MessageEntity.builder()
                .userId(request.getReceiverId())
                .title(request.getTitle())
                .content(request.getContent())
                .type(request.getType())
                .bizType(request.getBizType())
                .bizId(request.getBizId())
                .isRead((byte) 0)
                .build();

        // 保存消息
        Long messageId = messagePersistenceService.saveMessage(message);
        if (messageId == null) {
            log.warn("消息保存失败: userId={}, title={}", request.getReceiverId(), request.getTitle());
            return null;
        }

        log.debug("消息已创建: id={}, userId={}, title={}", messageId, request.getReceiverId(), request.getTitle());

        // 事务后发布
        if (afterCommitAction != null) {
            if (TransactionSynchronizationManager.isActualTransactionActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        try {
                            afterCommitAction.accept(messageId);
                        } catch (Exception e) {
                            log.error("事务后发布失败: messageId={}", messageId, e);
                        }
                    }
                });
            } else {
                // 没有活跃事务，直接执行
                try {
                    afterCommitAction.accept(messageId);
                } catch (Exception e) {
                    log.error("发布失败: messageId={}", messageId, e);
                }
            }
        }

        return messageId;
    }

    /**
     * 创建并发送消息（无事务后回调）
     */
    public Long sendNotification(NotificationRequest request) {
        return sendNotification(request, null, true);
    }

    /**
     * 创建并发送消息（无去重检查）
     */
    public Long sendNotificationWithoutDuplicateCheck(NotificationRequest request, Consumer<Long> afterCommitAction) {
        return sendNotification(request, afterCommitAction, false);
    }

    // ==================== 便捷方法 ====================

    /**
     * 发送合同消息
     *
     * @param receiverId 接收人ID
     * @param bizType 业务类型
     * @param agreementId 合同ID
     * @param title 标题
     * @param content 内容
     * @param afterCommitAction 事务后回调
     * @return 消息ID
     */
    public Long sendAgreementMessage(Long receiverId, String bizType, Long agreementId,
                                      String title, String content, Consumer<Long> afterCommitAction) {
        NotificationRequest request = NotificationRequest.builder()
                .receiverId(receiverId)
                .title(title)
                .content(content)
                .type("AGREEMENT")
                .bizType(bizType)
                .bizId(agreementId)
                .build();
        return sendNotification(request, afterCommitAction);
    }

    /**
     * 发送预约消息
     */
    public Long sendAppointmentMessage(Long receiverId, Long appointmentId,
                                        String title, String content, Consumer<Long> afterCommitAction) {
        return sendAppointmentMessage(receiverId, "APPOINTMENT", appointmentId, title, content, afterCommitAction);
    }

    public Long sendAppointmentMessage(Long receiverId, String bizType, Long appointmentId,
                                        String title, String content, Consumer<Long> afterCommitAction) {
        NotificationRequest request = NotificationRequest.builder()
                .receiverId(receiverId)
                .title(title)
                .content(content)
                .type("APPOINTMENT")
                .bizType(bizType)
                .bizId(appointmentId)
                .build();
        return sendNotification(request, afterCommitAction);
    }

    /**
     * 发送报修消息
     */
    public Long sendRepairMessage(Long receiverId, Long repairOrderId,
                                   String title, String content, Consumer<Long> afterCommitAction) {
        return sendRepairMessage(receiverId, "REPAIR", repairOrderId, title, content, afterCommitAction);
    }

    public Long sendRepairMessage(Long receiverId, String bizType, Long repairOrderId,
                                   String title, String content, Consumer<Long> afterCommitAction) {
        NotificationRequest request = NotificationRequest.builder()
                .receiverId(receiverId)
                .title(title)
                .content(content)
                .type("REPAIR")
                .bizType(bizType)
                .bizId(repairOrderId)
                .build();
        return sendNotification(request, afterCommitAction);
    }

    /**
     * 发送账单消息
     */
    public Long sendBillMessage(Long receiverId, Long billId,
                                 String title, String content, Consumer<Long> afterCommitAction) {
        return sendBillMessage(receiverId, "BILL", billId, title, content, afterCommitAction);
    }

    public Long sendBillMessage(Long receiverId, String bizType, Long billId,
                                 String title, String content, Consumer<Long> afterCommitAction) {
        NotificationRequest request = NotificationRequest.builder()
                .receiverId(receiverId)
                .title(title)
                .content(content)
                .type("BILL")
                .bizType(bizType)
                .bizId(billId)
                .build();
        return sendNotification(request, afterCommitAction);
    }

    /**
     * 发送房源消息
     */
    public Long sendHouseMessage(Long receiverId, Long houseId,
                                  String title, String content, Consumer<Long> afterCommitAction) {
        return sendHouseMessage(receiverId, "HOUSE", houseId, title, content, afterCommitAction);
    }

    public Long sendHouseMessage(Long receiverId, String bizType, Long houseId,
                                  String title, String content, Consumer<Long> afterCommitAction) {
        NotificationRequest request = NotificationRequest.builder()
                .receiverId(receiverId)
                .title(title)
                .content(content)
                .type("SYSTEM")
                .bizType(bizType)
                .bizId(houseId)
                .build();
        return sendNotification(request, afterCommitAction);
    }
}
