package com.bcm.service;

import com.bcm.entity.PaymentMethod;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** Kết quả đã xác thực từ cổng thanh toán, chỉ tồn tại khi chạy. Trình duyệt không có quyền xác nhận thanh toán. */
public record PaymentNotification(UUID attemptId, PaymentMethod method, BigDecimal amount,
                                  boolean providerSuccess, String transactionId, LocalDateTime transactionDate,
                                  boolean terminalFailure) {
    /**
     * Khởi tạo dữ liệu kết quả đã quy đổi dùng cho bước đối soát thanh toán.
     */
    public PaymentNotification(UUID attemptId, PaymentMethod method, BigDecimal amount,
                               boolean providerSuccess, String transactionId, LocalDateTime transactionDate) {
        this(attemptId, method, amount, providerSuccess, transactionId, transactionDate, false);
    }
}
