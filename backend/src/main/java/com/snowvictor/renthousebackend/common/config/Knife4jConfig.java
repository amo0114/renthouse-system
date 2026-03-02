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
}
