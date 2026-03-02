package com.snowvictor.renthousebackend.common.config;

import com.snowvictor.renthousebackend.common.constant.MqConstants;
import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.boot.autoconfigure.amqp.SimpleRabbitListenerContainerFactoryConfigurer;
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


    /**
     * 消息转换器
     * @return
     */

    @Bean
    public MessageConverter messageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            SimpleRabbitListenerContainerFactoryConfigurer configurer,
            ConnectionFactory connectionFactory
    ) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        configurer.configure(factory, connectionFactory);
        factory.setMessageConverter(messageConverter());
        return factory;
    }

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

    /**
     * 合同业务交换机
     * @return
     */
    @Bean
    public CustomExchange agreementExchange(){
        Map<String, Object> args = new HashMap<>();
        args.put("x-delayed-type","direct");
        return new CustomExchange(MqConstants.AGREEMENT_EXCHANGE,"x-delayed-message",true,false,args);
    }

    @Bean
    public Queue agreementTimeOutQueue(){
        return new Queue(MqConstants.AGREEMENT_TIMEOUT_QUEUE,true);
    }

    @Bean
    public Binding agreementTimeOutBinding(){
        return BindingBuilder.bind(agreementTimeOutQueue())
                .to(agreementExchange())
                .with(MqConstants.AGREEMENT_TIMEOUT_ROUTING_KEY)
                .noargs();
    }

    /**
     * 房源业务交换机
     */
    @Bean
    public DirectExchange houseExchange(){
        return new DirectExchange(MqConstants.HOUSE_EXCHANGE,true,false);
    }
    /**
     * 浏览量统计队列
     */
    @Bean
    public Queue houseViewQueue(){
        return new Queue(MqConstants.HOUSE_VIEW_QUEUE,true);
    }
    /**
     * 绑定浏览量队列到交换机
     */
    @Bean
    public Binding houseViewBinding(){
        return BindingBuilder.bind(houseViewQueue())
                .to(houseExchange())
                .with(MqConstants.HOUSE_VIEW_ROUTING_KEY);
    }

    /**
     * 账单逾期检测交换机（延迟消息）
     */
    @Bean
    public CustomExchange billOverdueExchange() {
        Map<String, Object> args = new HashMap<>();
        args.put("x-delayed-type", "direct");
        return new CustomExchange(MqConstants.BILL_OVERDUE_EXCHANGE, "x-delayed-message", true, false, args);
    }

    /**
     * 账单逾期检测队列
     */
    @Bean
    public Queue billOverdueQueue() {
        return new Queue(MqConstants.BILL_OVERDUE_QUEUE, true);
    }

    /**
     * 绑定逾期队列到交换机
     */
    @Bean
    public Binding billOverdueBinding() {
        return BindingBuilder.bind(billOverdueQueue())
                .to(billOverdueExchange())
                .with(MqConstants.BILL_OVERDUE_ROUTING_KEY)
                .noargs();
    }

    /**
     * 预约超时处理交换机(延迟消息)
     */
    @Bean
    public CustomExchange appointmentExchange(){
        Map<String,Object> args = new HashMap<>();
        args.put("x-delayed-type","direct");
        return new CustomExchange(MqConstants.APPOINTMENT_EXCHANGE,"x-delayed-message",true,false,args);
    }
    /**
     * 预约超时队列
     */
    @Bean
    public Queue appointmentTimeoutQueue(){
        return new Queue(MqConstants.APPOINTMENT_TIMEOUT_QUEUE,true);
    }

    /**
     * 绑定预约超时队列到交换机
     */
    @Bean
    public Binding appointmentTimeoutBinding(){
        return BindingBuilder.bind(appointmentTimeoutQueue())
                .to(appointmentExchange())
                .with(MqConstants.APPOINTMENT_TIMEOUT_ROUTING_KEY)
                .noargs();
    }

}
