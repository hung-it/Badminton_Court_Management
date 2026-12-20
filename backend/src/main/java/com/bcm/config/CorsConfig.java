package com.bcm.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

import java.util.Arrays;

/**
 * CorsConfig - Cấu hình chia sẻ tài nguyên khác nguồn (CORS)
 *
 * Cho phép frontend React ở tên miền khác gọi API.
 *
 * Môi trường phát triển
 * - Máy chủ Vite: http://localhost:5173
 * - Máy chủ React: http://localhost:3000
 *
 * Môi trường triển khai
 * - Thay bằng tên miền thật (ví dụ https://badminton-app.com).
 */
@Configuration
public class CorsConfig {

    /**
     * Đăng ký bộ lọc CORS để cho phép các origin frontend đã cấu hình gọi API.
     */
    @Bean
    public CorsFilter corsFilter() {
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        CorsConfiguration config = new CorsConfiguration();

        // Cho phép gửi thông tin xác thực (cookie và header Authorization).
        config.setAllowCredentials(true);

        // Cho phép các địa chỉ frontend gọi API.
        config.setAllowedOrigins(Arrays.asList(
                "http://localhost:5173",  // Máy chủ phát triển Vite
                "http://127.0.0.1:5173",  // Web quản trị mở qua địa chỉ IP loopback.
                "http://localhost:3000",  // Máy chủ phát triển React
                "http://127.0.0.1:5174",  // Máy chủ Vite của web khách hàng.
                "http://localhost:5174"  // Máy chủ Vite của web khách hàng.
                // TODO: Thêm tên miền chính thức khi triển khai.
        ));

        // Cho phép tất cả header.
        config.addAllowedHeader("*");

        // Cho phép tất cả phương thức HTTP như GET, POST, PUT và DELETE.
        config.addAllowedMethod("*");

        // Cho phép frontend đọc các header trong phản hồi.
        config.setExposedHeaders(Arrays.asList(
                "Authorization",
                "Content-Type",
                "X-Total-Count"  // Phục vụ phân trang.
        ));

        // Đường dẫn servlet không bao gồm tiền tố /api do Spring Boot cấu hình.
        source.registerCorsConfiguration("/**", config);

        return new CorsFilter(source);
    }
}
