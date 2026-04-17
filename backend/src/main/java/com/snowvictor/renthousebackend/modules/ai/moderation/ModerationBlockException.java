package com.snowvictor.renthousebackend.modules.ai.moderation;

import lombok.Getter;

/**
 * 内容审核命中异常。由 {@link ModerationAdvisor} 抛出，
 * 上层统一捕获并转成 {@code event:moderation_block} 流式事件或标准 Result 错误。
 */
@Getter
public class ModerationBlockException extends RuntimeException {

    private final ModerationResult result;
    private final CheckScene scene;

    public ModerationBlockException(ModerationResult result, CheckScene scene) {
        super("Moderation blocked: ruleType=" + result.getRuleType() + ", scene=" + scene);
        this.result = result;
        this.scene = scene;
    }
}
