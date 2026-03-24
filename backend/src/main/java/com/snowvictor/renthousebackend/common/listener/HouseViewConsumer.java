package com.snowvictor.renthousebackend.common.listener;

import com.snowvictor.renthousebackend.common.constant.MqConstants;
import com.snowvictor.renthousebackend.common.constant.RedisKeyConstants;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * @Author: MoYuan
 * @Date: 2026/1/27
 * @Description: 房源浏览量消费者
 *
 * 去重规则：
 * - 登录用户：同一 userId 24h 内只算一次
 * - 匿名用户：同一 visitorId (IP+UA Hash) 24h 内只算一次
 *
 * 注意：匿名用户标识基于 IP + User-Agent，可被伪造，仅作为防刷的轻量级方案。
 * 如需更严格的防刷，应在网关层配置可信代理或接入设备指纹服务。
 */
@Component
@Slf4j
public class HouseViewConsumer {
    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @RabbitListener(queues = MqConstants.HOUSE_VIEW_QUEUE)
    public void onMessage(Map<String, Object> msg) {
        try {
            if (msg == null) {
                throw rejectInvalidMessage("浏览消息为空");
            }
            Long houseId = parseHouseId(msg);
            String visitorId = resolveVisitorId(msg, houseId);

            // 同一访客 24h 内浏览只算一次（登录用户用 userId，匿名用户用 IP+UA Hash）
            String limitKey = RedisKeyConstants.HOUSE_VIEW_LIMIT + houseId + ":" + visitorId;
            Boolean isFirstView = stringRedisTemplate.opsForValue().setIfAbsent(limitKey, "1", 24, TimeUnit.HOURS);
            if (Boolean.TRUE.equals(isFirstView)) {
                // 设置成功，表示该访客 24h 内第一次浏览
                String deltaKey = RedisKeyConstants.HOUSE_VIEW_DELTA + houseId;
                // 浏览量 +1
                stringRedisTemplate.opsForValue().increment(deltaKey);
                // 记录哪些房源发生变化
                stringRedisTemplate.opsForSet().add(RedisKeyConstants.HOUSE_SYNC_SET, houseId.toString());
                log.debug("成功记录有效浏览，房源ID: {}, 访客ID: {}", houseId, visitorId);
            }
        } catch (AmqpRejectAndDontRequeueException e) {
            throw e;
        } catch (RuntimeException e) {
            log.error("记录有效浏览失败，将交由 MQ 重试", e);
            throw e;
        }
    }

    private Long parseHouseId(Map<String, Object> msg) {
        Object houseIdValue = msg.get("houseId");
        if (houseIdValue == null) {
            throw rejectInvalidMessage("浏览消息缺少 houseId: " + msg);
        }
        try {
            return Long.valueOf(houseIdValue.toString());
        } catch (NumberFormatException e) {
            throw rejectInvalidMessage("浏览消息 houseId 非法: " + houseIdValue);
        }
    }

    private String resolveVisitorId(Map<String, Object> msg, Long houseId) {
        if (msg.containsKey("visitorId") && msg.get("visitorId") != null) {
            String visitorId = msg.get("visitorId").toString();
            if (!visitorId.isBlank()) {
                return visitorId;
            }
        }
        if (msg.containsKey("userId") && msg.get("userId") != null) {
            String visitorId = msg.get("userId").toString();
            if (!visitorId.isBlank()) {
                log.debug("收到旧格式浏览消息，houseId={}, userId={}", houseId, visitorId);
                return visitorId;
            }
        }
        throw rejectInvalidMessage("浏览消息缺少 visitorId/userId, houseId=" + houseId);
    }

    private AmqpRejectAndDontRequeueException rejectInvalidMessage(String message) {
        log.warn(message);
        return new AmqpRejectAndDontRequeueException(message);
    }
}
