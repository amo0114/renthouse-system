package com.snowvictor.renthousebackend.common.constant;

/**
 * @Author: MoYuan
 * @Date: 2026/1/26
 * @Description: 消息队列常量
 */
public interface MqConstants {
    /**
     * 文件处理交换机
     */
    String FILE_EXCHANGE = "file.exchange";

    /**
     * 文件物理删除队列
     */
    String FILE_DELETE_QUEUE = "file.delete.queue";

    /**
     * 文件物理删除路由键
     */
    String FILE_DELETE_ROUTING_KEY = "file.delete.routing";
}
