package com.snowvictor.renthousebackend.modules.ai.prompt;

import com.snowvictor.renthousebackend.modules.system.enums.UserRoleEnum;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 组装 AI System Prompt。
 */
@Component
@RequiredArgsConstructor
public class PromptAssembler {

    private static final List<String> BASE_TEMPLATE_PATHS = List.of(
            "prompts/ai/base/identity.md",
            "prompts/ai/base/guardrails.md",
            "prompts/ai/base/output-style.md"
    );

    private final PromptTemplateLoader promptTemplateLoader;
    private final ToolCapabilityFormatter toolCapabilityFormatter;

    public String build(UserRoleEnum role, Long userId, String now) {
        PromptContext context = new PromptContext(
                role,
                userId,
                now,
                toolCapabilityFormatter.format(role, userId)
        );

        return List.of(
                        joinTemplates(BASE_TEMPLATE_PATHS, context),
                        render(promptTemplateLoader.load(roleTemplatePath(role)), context),
                        render(promptTemplateLoader.load("prompts/ai/runtime/capabilities.md"), context),
                        render(promptTemplateLoader.load("prompts/ai/runtime/tool-policy.md"), context)
                ).stream()
                .filter(part -> !part.isBlank())
                .collect(Collectors.joining("\n\n"));
    }

    private String joinTemplates(List<String> paths, PromptContext context) {
        return paths.stream()
                .map(promptTemplateLoader::load)
                .map(template -> render(template, context))
                .filter(part -> !part.isBlank())
                .collect(Collectors.joining("\n\n"));
    }

    private String render(String template, PromptContext context) {
        String rendered = template;
        for (Map.Entry<String, String> entry : context.variables().entrySet()) {
            rendered = rendered.replace("{" + entry.getKey() + "}", entry.getValue());
        }
        return rendered;
    }

    private String roleTemplatePath(UserRoleEnum role) {
        return switch (role) {
            case TENANT -> "prompts/ai/roles/tenant.md";
            case LANDLORD -> "prompts/ai/roles/landlord.md";
            case ADMIN -> "prompts/ai/roles/admin.md";
        };
    }
}
