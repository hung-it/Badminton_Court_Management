package com.bcm.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * SwaggerConfig - Cấu hình tài liệu API
 *
 * Địa chỉ Swagger UI: http://localhost:8080/api/swagger-ui.html
 * OpenAPI dạng JSON: http://localhost:8080/api/api-docs
 *
 * Chức năng
 * - Gọi thử API trực tiếp.
 * - Xác thực bằng JWT Bearer.
 * - Ví dụ yêu cầu và phản hồi.
 * - Mô tả cấu trúc dữ liệu.
 */
@Configuration
public class SwaggerConfig {

    /**
     * Khai báo thông tin API và cấu hình Bearer token cho Swagger UI.
     */
    @Bean
    public OpenAPI customOpenAPI() {
        // Cơ chế xác thực bằng JWT Bearer.
        final String securitySchemeName = "Bearer Authentication";

        return new OpenAPI()
                // Thông tin API
                .info(new Info()
                        .title("Badminton Court Management API")
                        .version("1.0.0")
                        .description("REST API for Badminton Court Booking and POS System\n\n" +
                                "Features:\n" +
                                "- JWT Authentication & Authorization\n" +
                                "- Court Booking with Anti-Double Booking\n" +
                                "- 3-Tier Promotion System\n" +
                                "- POS & Inventory Management\n" +
                                "- Payment Integration (VNPay Sandbox)")
                        .contact(new Contact()
                                .name("BCM Development Team")
                                .email("support@bcm.com")
                                .url("https://github.com/your-repo"))
                        .license(new License()
                                .name("MIT License")
                                .url("https://opensource.org/licenses/MIT")))

                // Cấu hình máy chủ
                .servers(List.of(
                        new Server()
                                .url("http://localhost:8080/api")
                                .description("Local Development Server"),
                        new Server()
                                .url("https://api.bcm.com")
                                .description("Production Server (TODO)")
                ))

                // Cấu hình bảo mật bằng JWT Bearer.
                .addSecurityItem(new SecurityRequirement().addList(securitySchemeName))
                .components(new Components()
                        .addSecuritySchemes(securitySchemeName,
                                new SecurityScheme()
                                        .name(securitySchemeName)
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")
                                        .description("Enter JWT token (without 'Bearer ' prefix)")
                        )
                );
    }
}
