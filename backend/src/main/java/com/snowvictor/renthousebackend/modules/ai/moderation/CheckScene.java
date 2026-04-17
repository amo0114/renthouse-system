package com.snowvictor.renthousebackend.modules.ai.moderation;

/**
 * 内容审核场景。
 * <p>
 * INPUT  — 用户提问，入模型前检测
 * OUTPUT — 模型回答（含流式分片），出模型后检测
 * </p>
 */
public enum CheckScene {
    INPUT,
    OUTPUT
}
