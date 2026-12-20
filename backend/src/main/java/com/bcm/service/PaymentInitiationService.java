package com.bcm.service;

import com.bcm.dto.request.CreatePaymentAttemptRequest;
import com.bcm.dto.response.PaymentAttemptResponse;
import com.bcm.exception.BadRequestException;
import com.bcm.entity.PaymentMethod;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Điều phối bước khởi tạo thanh toán từ lúc tìm lần thử hợp lệ đến lúc trả liên kết thanh toán cho khách.
 */
@Service
@RequiredArgsConstructor
public class PaymentInitiationService {
    private final PaymentAttemptService attempts;
    private final PaymentGatewayPreparation preparation;
    private final VnPayGateway vnpay;

    /**
     * Chuẩn bị lần thử và dữ liệu cổng, rồi trả thông tin điều hướng để khách thực hiện thanh toán.
     */
    @Transactional(propagation = Propagation.NEVER)
    public PaymentAttemptResponse initiate(UUID bookingId, CreatePaymentAttemptRequest request, String remoteAddress) {
        if (request == null) { throw new BadRequestException("Payment method is required"); }
        if (request.getPaymentMethod() != PaymentMethod.VNPAY) {
            throw new BadRequestException("Customer booking payments only support VNPAY");
        }
        preparation.validateMethod(request.getPaymentMethod());
        var created = attempts.createOrReuseAttempt(bookingId, request,
                vnpay::validateConfiguration); // Commit tại đây qua proxy.
        var checked = attempts.recheckForInitiation(created.paymentAttemptId()); // Chỉ giữ khóa trong thời gian ngắn và nhả trước khi xử lý với cổng thanh toán.
        var checkout = vnpay.initiate(checked, remoteAddress);
        var current = attempts.recheckForInitiation(checked.paymentAttemptId()); // Không trả thông tin thanh toán nếu thời hạn hoặc trạng thái đã đổi.
        return new PaymentAttemptResponse(current.paymentAttemptId(), current.bookingId(), current.paymentMethod(),
                current.status(), current.amount(), current.bookingExpiresAt(), checkout, current.bookingStatus());
    }
}
