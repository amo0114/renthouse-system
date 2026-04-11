package com.snowvictor.renthousebackend.modules.agreement.helper;

import cn.hutool.core.util.StrUtil;
import com.snowvictor.renthousebackend.common.notification.NotificationAppService;
import com.snowvictor.renthousebackend.modules.agreement.entity.Agreement;
import com.snowvictor.renthousebackend.modules.agreement.mapper.AgreementMapper;
import com.snowvictor.renthousebackend.modules.agreement.publisher.AgreementMessagePublisher;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 合同消息辅助类
 *
 * <p>职责：封装合同相关的消息构建和发送逻辑
 *
 * @author MoYuan
 * @since 2026-04-04
 */
@Component
@RequiredArgsConstructor
public class AgreementNotificationHelper {

    private final NotificationAppService notificationAppService;
    private final AgreementMessagePublisher agreementMessagePublisher;
    private final HouseService houseService;
    private final AgreementMapper agreementMapper;

    /**
     * 发送合同消息
     *
     * @param receiverId  接收人ID
     * @param bizType     业务类型
     * @param agreementId 合同ID
     * @param title       标题
     * @param content     内容
     */
    public void sendAgreementMessage(Long receiverId, String bizType, Long agreementId,
                                      String title, String content) {
        Agreement agreement = agreementMapper.selectById(agreementId);
        String detail = buildAgreementNotifyDetail(agreement);
        String fullContent = content + (detail.isEmpty() ? "" : " " + detail);

        notificationAppService.sendAgreementMessage(receiverId, bizType, agreementId, title, fullContent,
                messageId -> agreementMessagePublisher.publish(messageId));
    }

    /**
     * 构建合同通知详情
     *
     * @param agreement 合同实体
     * @return 详情字符串
     */
    public String buildAgreementNotifyDetail(Agreement agreement) {
        if (agreement == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        House house = houseService.getById(agreement.getHouseId());
        if (house != null && StrUtil.isNotBlank(house.getTitle())) {
            sb.append("房源：").append(house.getTitle()).append("，");
        }
        if (agreement.getStartDate() != null && agreement.getEndDate() != null) {
            sb.append("租期：").append(agreement.getStartDate()).append(" ~ ").append(agreement.getEndDate()).append("，");
        }
        if (agreement.getRentMoney() != null) {
            sb.append("租金：").append(agreement.getRentMoney().toPlainString()).append("，");
        }
        if (StrUtil.isNotBlank(agreement.getPayMethod())) {
            sb.append("付款方式：").append(PayMethodHelper.formatPayMethod(agreement.getPayMethod())).append("，");
        }
        if (sb.length() == 0) {
            return "";
        }
        sb.setLength(sb.length() - 1);
        return sb.toString();
    }
}
