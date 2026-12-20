package com.bcm.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Ánh xạ khoản thu tại quầy hoặc giao dịch cổng thanh toán, gắn với một lượt đặt hoặc một hóa đơn.
 */
@Entity
@Table(name = "payment_transactions")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
public class PaymentTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    /**
     * Lượt đặt được thu tiền sân, nếu đây là giao dịch ở cấp lượt đặt.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booking_id")
    private Booking booking;

    /**
     * Hóa đơn được thu tiền, nếu đây là giao dịch ở cấp hóa đơn.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "invoice_id")
    private Invoice invoice;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 50)
    private PaymentMethod paymentMethod;

    /**
     * Mã giao dịch dùng để nhận diện và đối chiếu kết quả thanh toán.
     */
    @Column(name = "transaction_id", length = 255)
    private String transactionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PaymentStatus status = PaymentStatus.PENDING;

    /**
     * Số tiền mà lần thử hoặc phiếu thu ghi nhận.
     */
    @Column(name = "amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Column(name = "transaction_date")
    private LocalDateTime transactionDate;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "note", columnDefinition = "text")
    private String note;

    // Chỉ luồng thanh toán trực tuyến có xác minh hiện có mới ghi giá trị GATEWAY.
    /**
     * Nguồn phát sinh giao dịch để phân biệt khoản tại quầy với giao dịch qua cổng.
     */
    @Column(name = "source", nullable = false, length = 20)
    private String source = "GATEWAY";
    private UUID confirmedBy;
    /**
     * Mã tài khoản nhân viên hoặc quản trị đã xác nhận khoản thu tại quầy, khi áp dụng.
     */
    private UUID confirmedByUser;
}
