package com.bcm.exception;

/**
 * BadRequestException
 *
 * Ném khi yêu cầu không hợp lệ theo quy tắc nghiệp vụ.
 *
 * Ví dụ
 * if (booking.getExpiresAt().isBefore(LocalDateTime.now())) {
 *     throw new BadRequestException("Booking has expired");
 * }
 */
public class BadRequestException extends RuntimeException {

    /**
     * Khởi tạo ngoại lệ với thông tin mà bộ xử lý lỗi dùng để tạo phản hồi.
     */
    public BadRequestException(String message) {
        super(message);
    }
}
