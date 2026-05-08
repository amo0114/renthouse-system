package com.snowvictor.renthousebackend.common.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Knife4j + springdoc-openapi 配置
 * <p>
 * 分组策略：按端（H5用户端 / H5房东端 / 管理端 / 系统公共 / AI模块）拆分，
 * 每个分组拥有独立的 OpenAPI JSON 端点，可单独导入 Postman / ApiFox。
 * <p>
 * 文档地址：
 * - Knife4j UI:    /doc.html
 * - Swagger UI:    /swagger-ui/index.html
 * - 全量 JSON:     /v3/api-docs
 * - 分组 JSON:     /v3/api-docs/{group}  （如 /v3/api-docs/h5-user）
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "房屋租赁系统接口文档",
                version = "v1.0.0",
                description = "租房 H5 后端 API 文档",
                contact = @Contact(name = "MoYuan", email = "example@snowvictor.com")
        ),
        servers = {
                @Server(url = "http://localhost:8080", description = "本地开发环境"),
                @Server(url = "https://api.snowvictor.com", description = "生产环境")
        },
        security = {
                @SecurityRequirement(name = "Authorization")
        }
)
@SecurityScheme(
        name = "Authorization",
        type = SecuritySchemeType.APIKEY,
        in = SecuritySchemeIn.HEADER,
        paramName = "Authorization",
        description = "填写格式：Bearer {token}，例如：Bearer 6accf252-ed4b-46c8-9ef0-2072fe51edd3"
)
public class Knife4jConfig {

    // ======================== H5 用户端 ========================

    @Bean
    public GroupedOpenApi h5UserOpenApi() {
        return GroupedOpenApi.builder()
                .group("h5-user")
                .displayName("H5 用户端")
                .pathsToMatch(
                        "/house/**", "/favorites/**", "/browsingHistory/**",
                        "/chat/**", "/appointment/**", "/agreement/**",
                        "/repair/**", "/bill/rentBill/**", "/bill/paymentRecord/**",
                        "/message/**", "/user/**", "/map/**"
                )
                .pathsToExclude("/house/landlord/**", "/house/migration/**")
                .build();
    }

    // ======================== H5 房东端 ========================

    @Bean
    public GroupedOpenApi h5LandlordOpenApi() {
        return GroupedOpenApi.builder()
                .group("h5-landlord")
                .displayName("H5 房东端")
                .pathsToMatch("/house/landlord/**", "/bill/income/**")
                .build();
    }

    // ======================== 管理端 ========================

    @Bean
    public GroupedOpenApi adminOpenApi() {
        return GroupedOpenApi.builder()
                .group("admin")
                .displayName("管理端")
                .pathsToMatch("/admin/**")
                .build();
    }

    // ======================== 系统公共 ========================

    @Bean
    public GroupedOpenApi systemOpenApi() {
        return GroupedOpenApi.builder()
                .group("system")
                .displayName("系统公共")
                .pathsToMatch(
                        "/auth/**", "/dict/**", "/file/**",
                        "/system/**", "/house/migration/**"
                )
                .build();
    }

    // ======================== AI 模块 ========================

    @Bean
    public GroupedOpenApi aiOpenApi() {
        return GroupedOpenApi.builder()
                .group("ai")
                .displayName("AI 模块")
                .pathsToMatch("/ai/**")
                .build();
    }
}
