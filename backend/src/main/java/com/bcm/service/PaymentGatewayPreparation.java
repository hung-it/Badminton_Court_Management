package com.bcm.service;

import com.bcm.config.BookingPaymentConfig;
import com.bcm.dto.response.PaymentAttemptResponse.GatewayPreparation;
import com.bcm.entity.PaymentMethod;
import com.bcm.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

/** Chỉ tạo yêu cầu tại chỗ. Ký và gọi HTTP theo từng cổng thanh toán diễn ra ngoài transaction DB. */
@Component
@RequiredArgsConstructor
public class PaymentGatewayPreparation {
    private final BookingPaymentConfig config;

    /**
     * Kiểm tra phương thức thanh toán đang được bật và có cấu hình cần thiết.
     */
    public void validateMethod(PaymentMethod method) {
        if (method != PaymentMethod.VNPAY) {
            throw new BadRequestException("Customer booking payments only support VNPAY");
        }
        if (config.getEnabledMethods() == null || !config.getEnabledMethods().contains(method)) {
            throw new BadRequestException("Payment method is disabled");
        }
    }

    /**
     * Chuẩn bị liên kết hoặc dữ liệu gửi cho cổng tương ứng với lần thử thanh toán.
     */
    public GatewayPreparation prepare(PaymentMethod method, UUID attemptId, BigDecimal amount) {
        validateMethod(method);
        // Mã tham chiếu của bên bán dùng để đối chiếu nội bộ. Mã này khác transaction_id của cổng thanh toán.
        // VnPayGateway ký dữ liệu gửi VNPay sau khi transaction của service này kết thúc.
        return new GatewayPreparation(method, attemptId.toString(), amount, false);
    }
}
