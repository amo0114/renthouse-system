package com.snowvictor.renthousebackend.common.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.context.annotation.Configuration;

/**
 * Knife4j + springdoc-openapi 配置
 *
 * 访问文档地址：
 *   - Swagger UI:  /swagger-ui/index.html
 *   - Knife4j UI:  /doc.html
 *
 * 说明：
 *   - 使用 @OpenAPIDefinition 定义文档基础信息
 *   - 使用 @SecurityScheme 定义全局认证（此处为 Sa-Token 的 satoken Header）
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
        // 全局安全要求：所有接口默认带上 satoken（可以按需要在具体接口上关闭）
        security = {
                @SecurityRequirement(name = "satoken")
        }
)
// Sa-Token 默认 header 名叫 satoken，这里就直接用它
@SecurityScheme(
        name = "satoken",
        type = SecuritySchemeType.APIKEY,
        in = SecuritySchemeIn.HEADER,
        paramName = "satoken",
        description = "登录后返回的 Sa-Token，放在请求头 satoken 中"
)
public class Knife4jConfig {
    // 如果后续需要按模块分组文档，可以在这里加 GroupedOpenApi Bean。
    // 当前配置已经足够让 /doc.html 正常工作。
}
