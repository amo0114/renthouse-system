package com.snowvictor.renthousebackend.modules.ai.dto;

/**
 * AI 流式事件（重构后单一协议）
 * <p>
 * 每条 SSE 事件均为 JSON 序列化的此 record，type 字段判别语义。
 * </p>
 *
 * @param messageId 服务端生成的消息 ID（同一对话流共享）
 * @param type      事件类型：text | card | error | done
 * @param data      事件载荷（text=String, card=Map, error=String, done=null）
 * @param ts        服务端时间戳（毫秒）
 */
public record AiStreamEvent(
        String messageId,
        String type,
        Object data,
        Long ts
) {}
