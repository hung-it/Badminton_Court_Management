package com.bcm.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Ánh xạ một lượt đặt sân, gồm khách, trạng thái, thời hạn giữ chỗ và các khoản tiền đã chốt.
 */
@Entity
@Table(name = "bookings")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    /**
     * Tên người liên hệ đã lưu riêng cho lượt đặt, dùng khi khách đặt hộ hoặc đổi người liên hệ.
     */
    @Column(name = "contact_full_name", length = 255)
    private String contactFullName;

    /**
     * Số điện thoại liên hệ của lượt đặt, dùng để nhân viên xác nhận thông tin tại quầy.
     */
    @Column(name = "contact_phone", length = 20)
    private String contactPhone;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private BookingStatus status = BookingStatus.PENDING;

    /**
     * Tiền sân trước khi trừ ưu đãi, được lưu tại thời điểm chốt giá.
     */
    @Column(name = "court_fee", nullable = false, precision = 10, scale = 2)
    private BigDecimal courtFee;

    /**
     * Mức giảm tiền sân đang được ghi nhận trên lượt đặt.
     */
    @Column(name = "discount_amount", nullable = false, precision = 10, scale = 2)
    @org.hibernate.annotations.ColumnDefault("0")
    private BigDecimal discountAmount = new BigDecimal("0.00");

    /**
     * Mã ưu đãi được ghi nhận cho lượt đặt.
     */
    @Column(name = "promotion_code", length = 50)
    private String promotionCode;

    /**
     * Mã voucher khách đã yêu cầu dùng để dịch vụ có thể đối soát điều kiện.
     */
    @Column(name = "requested_voucher", length = 50)
    private String requestedVoucher;

    /**
     * Trả phần tiền sân sau khi xét mức giảm và dữ liệu chốt của lượt đặt.
     */
    public BigDecimal getFinalAmount() {
        return courtFee.subtract(discountAmount);
    }

    /**
     * Hạn của lượt giữ chỗ. Luồng hết hạn đối chiếu mốc này trước khi giải phóng khung.
     */
    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    /**
     * Mốc có thể giải phóng chỗ trong luồng rời màn hình thanh toán.
     */
    @Column(name = "checkout_release_at")
    private LocalDateTime checkoutReleaseAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private Staff createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by")
    private Staff updatedBy;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
