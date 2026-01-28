package com.snowvictor.renthousebackend.common.listener;

import com.snowvictor.renthousebackend.common.constant.MqConstants;
import com.snowvictor.renthousebackend.common.constant.RedisKeyConstants;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * @Author: MoYuan
 * @Date: 2026/1/27
 * @Description: 房源浏览量消费者
 */
@Component
@Slf4j
public class HouseViewConsumer {
    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @RabbitListener(queues = MqConstants.HOUSE_VIEW_QUEUE)
    public void onMessage(Map<String,Object> msg){
        try {
            // 同一用户24h内浏览只算一次
            Long houseId = Long.valueOf(msg.get("houseId").toString());
            Long userId = Long.valueOf(msg.get("userId").toString());
            String limitKey = RedisKeyConstants.HOUSE_VIEW_LIMIT + houseId + ":" + userId;
            Boolean isFirstView = stringRedisTemplate.opsForValue().setIfAbsent(limitKey, "1", 24, TimeUnit.HOURS);
            if (Boolean.TRUE.equals(isFirstView)) {
                // 设置成功,表示用户24h内第一次浏览
                String deltaKey = RedisKeyConstants.HOUSE_VIEW_DELTA + houseId;
                // 浏览量+1
                stringRedisTemplate.opsForValue().increment(deltaKey);
                // 记录哪些房源发生变化
                stringRedisTemplate.opsForSet().add(RedisKeyConstants.HOUSE_SYNC_SET, houseId.toString());
                log.info("成功记录有效浏览，房源ID: {}, 用户ID: {}", houseId, userId);
            }
        } catch (NumberFormatException e) {
            log.error("记录有效浏览失败!");
        }
    }
}
