package com.bcm.controller;

import com.bcm.dto.response.ApiResponse;
import com.bcm.exception.PaymentInitiationException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Chuyển lỗi khi khởi tạo thanh toán sang HTTP để frontend có thể báo lỗi phù hợp.
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = PaymentAttemptController.class)
public class PaymentInitiationExceptionHandler {
    /**
     * Ánh xạ lỗi khởi tạo thanh toán thành JSON và mã trạng thái HTTP.
     */
    @ExceptionHandler(PaymentInitiationException.class)
    public ResponseEntity<ApiResponse<Void>> handle(PaymentInitiationException ex) {
        return ResponseEntity.status(ex.getStatus()).body(ApiResponse.error(ex.getMessage()));
    }
}
