package com.snowvictor.renthousebackend.common.notification;

import cn.hutool.core.util.IdUtil;
import com.snowvictor.renthousebackend.modules.message.entity.SysMessage;
import com.snowvictor.renthousebackend.modules.message.enums.MessageTypeEnum;
import com.snowvictor.renthousebackend.modules.message.service.SysMessageService;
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
 * 解决问题：
 * 1. 消息构造代码重复
 * 2. 通知链路不一致（有的发MQ，有的不发）
 * 3. 事务后发布逻辑分散
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationAppService {

    private final SysMessageService sysMessageService;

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
        if (request.getReceiverId() == null || request.getBizId() == null) {
            log.warn("通知参数不完整，跳过发送: receiverId={}, bizId={}",
                    request.getReceiverId(), request.getBizId());
            return null;
        }

        // 去重检查
        if (checkDuplicate && request.getBizType() != null) {
            long existed = sysMessageService.lambdaQuery()
                    .eq(SysMessage::getUserId, request.getReceiverId())
                    .eq(SysMessage::getBizType, request.getBizType())
                    .eq(SysMessage::getBizId, request.getBizId())
                    .count();
            if (existed > 0) {
                log.debug("消息已存在，跳过重复发送: userId={}, bizType={}, bizId={}",
                        request.getReceiverId(), request.getBizType(), request.getBizId());
                return null;
            }
        }

        // 创建消息
        SysMessage message = new SysMessage();
        message.setId(IdUtil.getSnowflakeNextId());
        message.setUserId(request.getReceiverId());
        message.setTitle(request.getTitle());
        message.setContent(request.getContent());
        message.setType(request.getType());
        message.setBizType(request.getBizType());
        message.setBizId(request.getBizId());
        message.setIsRead((byte) 0);

        // 保存消息
        boolean saved = sysMessageService.save(message);
        if (!saved) {
            log.warn("消息保存失败: userId={}, title={}", request.getReceiverId(), request.getTitle());
            return null;
        }

        log.debug("消息已创建: id={}, userId={}, title={}", message.getId(), request.getReceiverId(), request.getTitle());

        // 事务后发布
        if (afterCommitAction != null) {
            Long messageId = message.getId();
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

        return message.getId();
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
     */
    public Long sendAgreementMessage(Long receiverId, String bizType, Long agreementId,
                                      String title, String content, Consumer<Long> afterCommitAction) {
        NotificationRequest request = NotificationRequest.builder()
                .receiverId(receiverId)
                .title(title)
                .content(content)
                .type(MessageTypeEnum.AGREEMENT)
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
        NotificationRequest request = NotificationRequest.builder()
                .receiverId(receiverId)
                .title(title)
                .content(content)
                .type(MessageTypeEnum.APPOINTMENT)
                .bizType("APPOINTMENT")
                .bizId(appointmentId)
                .build();
        return sendNotification(request, afterCommitAction);
    }

    /**
     * 发送报修消息
     */
    public Long sendRepairMessage(Long receiverId, Long repairOrderId,
                                   String title, String content, Consumer<Long> afterCommitAction) {
        NotificationRequest request = NotificationRequest.builder()
                .receiverId(receiverId)
                .title(title)
                .content(content)
                .type(MessageTypeEnum.REPAIR)
                .bizType("REPAIR")
                .bizId(repairOrderId)
                .build();
        return sendNotification(request, afterCommitAction);
    }

    /**
     * 发送账单消息
     */
    public Long sendBillMessage(Long receiverId, Long billId,
                                 String title, String content, Consumer<Long> afterCommitAction) {
        NotificationRequest request = NotificationRequest.builder()
                .receiverId(receiverId)
                .title(title)
                .content(content)
                .type(MessageTypeEnum.BILL)
                .bizType("BILL")
                .bizId(billId)
                .build();
        return sendNotification(request, afterCommitAction);
    }

    /**
     * 发送房源消息
     */
    public Long sendHouseMessage(Long receiverId, Long houseId,
                                  String title, String content, Consumer<Long> afterCommitAction) {
        NotificationRequest request = NotificationRequest.builder()
                .receiverId(receiverId)
                .title(title)
                .content(content)
                .type(MessageTypeEnum.SYSTEM)
                .bizType("HOUSE")
                .bizId(houseId)
                .build();
        return sendNotification(request, afterCommitAction);
    }
}
