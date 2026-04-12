package com.snowvictor.renthousebackend.modules.ai.prompt;

import com.snowvictor.renthousebackend.modules.ai.tools.AiToolProvider;
import com.snowvictor.renthousebackend.modules.system.enums.UserRoleEnum;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 将 AI 工具能力格式化为 Prompt 可读文本。
 */
@Component
@RequiredArgsConstructor
public class ToolCapabilityFormatter {

    private final AiToolProvider aiToolProvider;

    public String format(UserRoleEnum role, Long userId) {
        List<AiToolProvider.PromptCapability> capabilities = aiToolProvider.getPromptCapabilities(role, userId);
        if (capabilities.isEmpty()) {
            return "- 当前没有可调用的业务工具，只能提供平台流程解释，不能查询具体数据或执行操作。";
        }
        return capabilities.stream()
                .map(capability -> "- " + capability.title() + "：" + capability.summary())
                .collect(Collectors.joining("\n"));
    }
}
