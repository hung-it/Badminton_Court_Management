package com.bcm.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/** Chỉ dùng thông báo an toàn do máy chủ tạo, không chứa nội dung phản hồi từ cổng thanh toán, chữ ký hoặc thông tin xác thực. */
@Getter
public class PaymentInitiationException extends RuntimeException {
    private final HttpStatus status;

    /**
     * Khởi tạo ngoại lệ với thông tin mà bộ xử lý lỗi dùng để tạo phản hồi.
     */
    public PaymentInitiationException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }
}
