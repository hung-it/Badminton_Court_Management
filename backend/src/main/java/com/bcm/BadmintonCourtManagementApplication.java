package com.bcm;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * Lớp khởi động ứng dụng
 * Hệ thống quản lý sân cầu lông
 *
 * @SpringBootApplication = @Configuration + @EnableAutoConfiguration + @ComponentScan
 * @EnableJpaAuditing = Bật JPA Auditing để tự điền created_at và updated_at
 */
@SpringBootApplication
@EnableJpaAuditing
public class BadmintonCourtManagementApplication {

    /**
     * Chạy ứng dụng backend và để Spring Boot khởi tạo toàn bộ cấu hình, bean và máy chủ HTTP.
     */
    public static void main(String[] args) {
        SpringApplication.run(BadmintonCourtManagementApplication.class, args);

        System.out.println("\n" +
            "========================================\n" +
            "  Badminton Court Management API\n" +
            "  Status: RUNNING\n" +
            "  Port: 8080\n" +
            "  Context Path: /api\n" +
            "  Swagger UI: http://localhost:8080/api/swagger-ui.html\n" +
            "========================================\n"
        );
    }
}
