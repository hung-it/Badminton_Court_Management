package com.bcm.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;
import java.time.ZoneId;

/**
 * Cung cấp đồng hồ dùng chung để tính thời gian giữ chỗ, kiểm tra hạn và điều khiển thời gian trong kiểm thử.
 */
@Configuration
@EnableScheduling
public class BookingExpirationConfig {
    /**
     * Cố định đồng hồ nghiệp vụ theo múi giờ của ứng dụng để tính hạn nhất quán,
     * bất kể múi giờ JVM hoặc container. Các cột TIMESTAMP lưu giờ địa phương, không kèm múi giờ.
     * Đổi cấu hình booking.timezone nếu môi trường triển khai đổi múi giờ.
     */
    @Bean
    public Clock bookingExpirationClock(@Value("${booking.timezone:Asia/Ho_Chi_Minh}") String timeZone) {
        return Clock.system(ZoneId.of(timeZone));
    }
}
