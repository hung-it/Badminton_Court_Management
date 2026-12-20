package com.bcm.service;

import com.bcm.config.BookingPaymentConfig;
import com.bcm.entity.Booking;
import com.bcm.entity.PaymentStatus;
import com.bcm.repository.PaymentTransactionRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Quy tắc chung để xác định lượt đặt còn trong khoảng chờ xử lý thanh toán.
 *
 * <p>Khi có giao dịch PENDING và thời gian thực còn trong hạn {@code inFlightGrace} tính từ
 * hạn thanh toán, tác vụ hết hạn phải giữ chỗ để tránh bán khung giờ cho người khác.
 * Callback đến muộn từ cổng thanh toán vẫn được chốt trong khoảng này,
 * để số tiền đã thu của khách vẫn gắn với lượt đặt. Khoảng chờ bị giới hạn bởi
 * {@link BookingPaymentConfig#getInFlightGrace()} để giao dịch bị bỏ dở không giữ sân mãi.
 * Sau đó áp dụng quy trình hết hạn thông thường và quy tắc không hoàn tiền đã nêu trong tài liệu.
 */
@Component
public class PaymentInFlightPolicy {
    private final PaymentTransactionRepository payments;
    private final BookingPaymentConfig config;

    /**
     * Nhận các thành phần phụ thuộc và cấu hình dùng cho nghiệp vụ của lớp.
     */
    public PaymentInFlightPolicy(PaymentTransactionRepository payments, BookingPaymentConfig config) {
        this.payments = payments;
        this.config = config;
    }

    /** Trả về true khi một giao dịch PENDING của lượt đặt này còn trong khoảng chờ. */
    public boolean inFlight(Booking booking, LocalDateTime now) {
        if (!payments.existsByBookingIdAndStatus(booking.getId(), PaymentStatus.PENDING)) return false;
        var deadline = booking.getExpiresAt();
        // Lượt PENDING phải có hạn thanh toán. Nếu thiếu hạn, tiếp tục giữ chỗ
        // để tránh giải phóng lượt đặt đang thanh toán.
        return deadline == null || !now.isAfter(deadline.plus(config.getInFlightGrace()));
    }
}
