package com.bcm.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Ánh xạ một sân và khung giờ trong lượt đặt. Lưu ngày chơi và giá đã chốt của riêng khung.
 */
@Entity
@Table(name = "booking_details")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
public class BookingDetail {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    /**
     * Lượt đặt sở hữu dòng chi tiết này.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booking_id", nullable = false)
    private Booking booking;

    /**
     * Sân vật lý mà khách chọn cho khung chơi.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "court_id", nullable = false)
    private Court court;

    /**
     * Khung giờ danh mục dùng để xác định giờ chơi.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "time_slot_id", nullable = false)
    private TimeSlot timeSlot;

    /**
     * Ngày chơi tại cơ sở. Cùng với sân và khung giờ, trường này xác định slot cần chống đặt trùng.
     */
    @Column(name = "booking_date", nullable = false)
    private LocalDate bookingDate;

    /**
     * Giá riêng của khung sau khi chốt, được lưu để lịch sử không đổi theo giá danh mục.
     */
    @Column(name = "price", nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
