package com.snowvictor.renthousebackend.common.constant;

/**
 * @Author: MoYuan
 * @Date: 2026/1/26
 * @Description: 消息队列常量
 */
public interface MqConstants {

    /* ===================== 文件模块 ===================== */
    String FILE_EXCHANGE = "file.exchange";
    String FILE_DELETE_QUEUE = "file.delete.queue";
    String FILE_DELETE_ROUTING_KEY = "file.delete.routing";

    /* ===================== 房源模块 ===================== */
    String HOUSE_EXCHANGE = "house.exchange";
    String HOUSE_VIEW_QUEUE = "house.view.queue";
    String HOUSE_VIEW_ROUTING_KEY = "house.view.routing";

    /* ===================== 通知 / 消息模块 ===================== */
    String NOTIFY_EXCHANGE = "notify.exchange";
    String NOTIFY_DLX_EXCHANGE = "notify.dlx.exchange";

    // 预约通知
    String APPOINTMENT_CREATED_QUEUE = "notify.appointment.created.queue";
    String APPOINTMENT_CREATED_ROUTING_KEY = "notify.appointment.created";
    String APPOINTMENT_CREATED_DLQ = "notify.appointment.created.dlq";
    String APPOINTMENT_CREATED_DLX_ROUTING_KEY = "notify.appointment.created.dlx";
    // 签约房源 延迟交换机
    String AGREEMENT_EXCHANGE = "rent.agreement.delay.exchange";
    String AGREEMENT_TIMEOUT_QUEUE = "rent.agreement.timeout.queue";
    String AGREEMENT_TIMEOUT_ROUTING_KEY = "agreement.timeout";

    /* ===================== 预约超时处理 ===================== */
    /**
     * 预约延迟交换机（x-delayed-message 类型）
     */
    String APPOINTMENT_EXCHANGE = "rent.appointment.delay.exchange";
    /**
     * 预约超时队列
     */
    String APPOINTMENT_TIMEOUT_QUEUE = "rent.appointment.timeout.queue";
    /**
     * 预约超时路由键
     */
    String APPOINTMENT_TIMEOUT_ROUTING_KEY = "appointment.timeout";


    String APPOINTMENT_STATUS_QUEUE = "notify.appointment.status.queue";
    String APPOINTMENT_STATUS_ROUTING_KEY = "notify.appointment.status";

    // 账单通知
    String BILL_NOTIFY_QUEUE = "notify.bill.queue";
    String BILL_NOTIFY_ROUTING_KEY = "notify.bill";

    // 合同通知
    String AGREEMENT_NOTIFY_QUEUE = "notify.agreement.queue";
    String AGREEMENT_NOTIFY_ROUTING_KEY = "notify.agreement";
    String AGREEMENT_NOTIFY_DLQ = "notify.agreement.dlq";
    String AGREEMENT_NOTIFY_DLX_ROUTING_KEY = "notify.agreement.dlx";

    // 报修通知
    String REPAIR_NOTIFY_QUEUE = "notify.repair.queue";
    String REPAIR_NOTIFY_ROUTING_KEY = "notify.repair";
    String REPAIR_NOTIFY_DLQ = "notify.repair.dlq";
    String REPAIR_NOTIFY_DLX_ROUTING_KEY = "notify.repair.dlx";

    /* ===================== 账单逾期检测 ===================== */
    String BILL_OVERDUE_EXCHANGE = "bill.overdue.exchange";
    String BILL_OVERDUE_QUEUE = "bill.overdue.queue";
    String BILL_OVERDUE_ROUTING_KEY = "bill.overdue";
    String BILL_OVERDUE_DLX_EXCHANGE = "bill.overdue.dlx.exchange";
    String BILL_OVERDUE_DLQ = "bill.overdue.dlq";
    String BILL_OVERDUE_DLX_ROUTING_KEY = "bill.overdue.dlx";

    /* ===================== AI 聊天落库 ===================== */
    String AI_EXCHANGE          = "ai.exchange";
    String AI_MSG_PERSIST_QUEUE = "ai.message.persist.queue";
    String AI_MSG_PERSIST_KEY   = "ai.message.persist";
    String AI_SESSION_UPSERT_QUEUE = "ai.session.upsert.queue";
    String AI_SESSION_UPSERT_KEY   = "ai.session.upsert";
}
