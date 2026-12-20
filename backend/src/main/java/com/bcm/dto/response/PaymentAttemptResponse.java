package com.bcm.dto.response;

import com.bcm.entity.PaymentMethod;
import com.bcm.entity.PaymentStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Kết quả lần thử thanh toán và thông tin frontend cần để tiếp tục bước thanh toán.
 */
public record PaymentAttemptResponse(UUID paymentAttemptId, UUID bookingId, PaymentMethod paymentMethod,
                                     PaymentStatus status, BigDecimal amount, /** Hạn giữ chỗ hiện tại của lượt đặt gắn với lần thử thanh toán. */ LocalDateTime bookingExpiresAt,
                                     /**
                                      * Thông tin điều hướng do backend chuẩn bị cho phương thức thanh toán đang sử dụng.
                                      */
                                     GatewayPreparation gatewayPreparation,
                                     com.bcm.entity.BookingStatus bookingStatus) {
    /**
     * Khởi tạo phản hồi từ các giá trị thành phần, dùng giá trị mặc định cho trường không nhận qua overload này.
     */
    public PaymentAttemptResponse(UUID paymentAttemptId, UUID bookingId, PaymentMethod paymentMethod,
                                  PaymentStatus status, BigDecimal amount, LocalDateTime bookingExpiresAt,
                                  GatewayPreparation gatewayPreparation) {
        this(paymentAttemptId, bookingId, paymentMethod, status, amount, bookingExpiresAt, gatewayPreparation, null);
    }
    /**
     * Dữ liệu cổng thanh toán hoặc URL mà frontend cần để tiếp tục lần thử.
     */
    @Schema(description = "Runtime checkout artifacts. Checkout readiness means initiation only; payment remains PENDING.")
    public record GatewayPreparation(PaymentMethod provider, String merchantReference, BigDecimal amount,
                                     boolean checkoutReady, String checkoutUrl, String qrCodeData, String deeplink,
                                     String checkoutBlocker) {
        /**
         * Khởi tạo phản hồi từ các giá trị thành phần, dùng giá trị mặc định cho trường không nhận qua overload này.
         */
        public GatewayPreparation(PaymentMethod provider, String merchantReference, BigDecimal amount, boolean checkoutReady) {
            this(provider, merchantReference, amount, checkoutReady, null, null, null, null);
        }

        /**
         * Khởi tạo phản hồi từ các giá trị thành phần, dùng giá trị mặc định cho trường không nhận qua overload này.
         */
        public GatewayPreparation(PaymentMethod provider, String merchantReference, BigDecimal amount,
                                  boolean checkoutReady, String checkoutUrl, String qrCodeData, String deeplink) {
            this(provider, merchantReference, amount, checkoutReady, checkoutUrl, qrCodeData, deeplink, null);
        }

        // Log phản hồi ở mức DEBUG của Spring MVC không được ghi URL thanh toán đã ký hoặc dữ liệu từ cổng thanh toán.
        /**
         * Tạo chuỗi phục vụ chẩn đoán đã giới hạn thông tin nhạy cảm của yêu cầu thanh toán.
         */
        @Override
        public String toString() {
            return "GatewayPreparation[provider=" + provider + ", checkoutReady=" + checkoutReady + "]";
        }
    }
}
