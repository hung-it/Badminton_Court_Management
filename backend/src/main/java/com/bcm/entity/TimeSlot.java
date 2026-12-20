package com.bcm.entity;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.Setter;

/**
 * Ánh xạ giờ bắt đầu, giờ kết thúc và hệ số giá của một khung đặt sân.
 */
@Entity
@Table(name = "time_slots")
@Getter
@Setter
public class TimeSlot extends BaseEntity {
    /**
     * Giờ bắt đầu của khung theo giờ địa phương của sân.
     */
    @Column(name = "start_time", nullable = false)
    private java.time.LocalTime startTime;

    /**
     * Giờ kết thúc của khung. Dịch vụ quản trị kiểm tra khoảng giờ hợp lệ.
     */
    @Column(name = "end_time", nullable = false)
    private java.time.LocalTime endTime;

    /**
     * Hệ số nhân với giá cơ bản của sân để tính giá của khung giờ.
     */
    @Column(name = "price_multiplier", nullable = false, precision = 3, scale = 2)
    private java.math.BigDecimal priceMultiplier;
}
