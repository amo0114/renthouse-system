package com.snowvictor.renthousebackend.common.config;

import com.snowvictor.renthousebackend.common.constant.MqConstants;
import org.springframework.amqp.core.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

/**
 * @Author: MoYuan
 * @Date: 2026/1/26
 * @Description: RabbitMQ 消息中间件配置
 */
@Configuration
public class RabbitConfig {
    @Bean
    public CustomExchange fileExchange(){
        Map<String, Object> args = new HashMap<>();
        args.put("x-delayed-type", "direct");
        return new CustomExchange(MqConstants.FILE_EXCHANGE, "x-delayed-message", true, false, args);
    }

    @Bean
    public Queue fileDeleteQueue(){
        return new Queue(MqConstants.FILE_DELETE_QUEUE, true);
    }

    @Bean
    public Binding fileDeleteBinding(){
        return BindingBuilder.bind(fileDeleteQueue())
                .to(fileExchange())
                .with(MqConstants.FILE_DELETE_ROUTING_KEY)
                .noargs();
    }
}
