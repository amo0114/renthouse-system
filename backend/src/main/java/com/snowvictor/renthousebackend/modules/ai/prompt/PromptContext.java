package com.snowvictor.renthousebackend.modules.ai.prompt;

import com.snowvictor.renthousebackend.modules.system.enums.UserRoleEnum;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Prompt 运行时上下文。
 */
public record PromptContext(
        UserRoleEnum role,
        Long userId,
        String now,
        String availableToolsText
) {

    public Map<String, String> variables() {
        Map<String, String> variables = new LinkedHashMap<>();
        variables.put("now", safe(now));
        variables.put("availableToolsText", safe(availableToolsText));
        return variables;
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
