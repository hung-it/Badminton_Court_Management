package com.bcm.exception;

/**
 * DuplicateResourceException
 *
 * Ném khi tạo dữ liệu trùng, ví dụ email hoặc khung giờ đặt sân.
 *
 * Ví dụ
 * if (userRepository.existsByEmail(email)) {
 *     throw new DuplicateResourceException("Email already exists: " + email);
 * }
 */
public class DuplicateResourceException extends RuntimeException {

    /**
     * Khởi tạo ngoại lệ với thông tin mà bộ xử lý lỗi dùng để tạo phản hồi.
     */
    public DuplicateResourceException(String message) {
        super(message);
    }

    /**
     * Khởi tạo ngoại lệ với thông tin mà bộ xử lý lỗi dùng để tạo phản hồi.
     */
    public DuplicateResourceException(String resourceName, String fieldName, Object fieldValue) {
        super(String.format("%s already exists with %s: '%s'", resourceName, fieldName, fieldValue));
    }
}
