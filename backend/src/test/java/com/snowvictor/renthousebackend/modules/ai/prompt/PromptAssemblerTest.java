package com.snowvictor.renthousebackend.modules.ai.prompt;

import com.snowvictor.renthousebackend.modules.ai.tools.AiToolProvider;
import com.snowvictor.renthousebackend.modules.system.enums.UserRoleEnum;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PromptAssemblerTest {

    @Test
    void shouldAssemblePromptWithRuntimeCapabilities() {
        AiToolProvider aiToolProvider = mock(AiToolProvider.class);
        when(aiToolProvider.getPromptCapabilities(UserRoleEnum.TENANT, 101L)).thenReturn(List.of(
                new AiToolProvider.PromptCapability("房源搜索", "可根据城市、区县、预算、户型和关键词搜索可租房源。"),
                new AiToolProvider.PromptCapability("房源详情", "可在已知房源 ID 时查看房源完整详情。")
        ));

        PromptAssembler promptAssembler = new PromptAssembler(
                new PromptTemplateLoader(),
                new ToolCapabilityFormatter(aiToolProvider)
        );

        String prompt = promptAssembler.build(UserRoleEnum.TENANT, 101L, "2026-03-21 18:30:00");

        assertThat(prompt)
                .contains("你是「小寓」")
                .contains("## 你的角色：租客助手")
                .contains("房源搜索")
                .contains("2026-03-21 18:30:00")
                .doesNotContain("{availableToolsText}")
                .doesNotContain("{now}");
    }

    @Test
    void shouldFallbackWhenNoToolCapabilityAvailable() {
        AiToolProvider aiToolProvider = mock(AiToolProvider.class);
        when(aiToolProvider.getPromptCapabilities(UserRoleEnum.ADMIN, 1L)).thenReturn(List.of());

        ToolCapabilityFormatter formatter = new ToolCapabilityFormatter(aiToolProvider);

        String capabilityText = formatter.format(UserRoleEnum.ADMIN, 1L);

        assertThat(capabilityText).contains("当前没有可调用的业务工具");
    }
}
