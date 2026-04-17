package com.snowvictor.renthousebackend.modules.ai.moderation;

/**
 * 内容审核服务抽象。
 * <p>
 * 实现方：
 * <ul>
 *   <li>{@link LocalDfaModerationService} — 本地 DFA 词库，默认启用</li>
 *   <li>后续可扩展云服务实现（阿里云/腾讯云内容安全），通过 {@code ai.moderation.provider} 配置切换</li>
 * </ul>
 * </p>
 */
public interface ContentModerationService {

    ModerationResult check(String text, CheckScene scene);
}
