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

    /**
     * 房源业务交换机
     */
    String HOUSE_EXCHANGE = "house.exchange";

    /**
     * 房源浏览量增加队列
     */
    String HOUSE_VIEW_QUEUE = "house.view.queue";

    /**
     * 房源浏览量路由键
     */
    String HOUSE_VIEW_ROUTING_KEY = "house.view.routing";
}
