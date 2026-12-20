package com.bcm.exception;

/**
 * ResourceNotFoundException
 *
 * Ném khi không tìm thấy dữ liệu, ví dụ người dùng, lượt đặt sân hoặc sản phẩm.
 *
 * Ví dụ
 * User user = userRepository.findById(id)
 *     .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
 */
public class ResourceNotFoundException extends RuntimeException {

    /**
     * Khởi tạo ngoại lệ với thông tin mà bộ xử lý lỗi dùng để tạo phản hồi.
     */
    public ResourceNotFoundException(String message) {
        super(message);
    }

    /**
     * Khởi tạo ngoại lệ với thông tin mà bộ xử lý lỗi dùng để tạo phản hồi.
     */
    public ResourceNotFoundException(String resourceName, String fieldName, Object fieldValue) {
        super(String.format("%s not found with %s: '%s'", resourceName, fieldName, fieldValue));
    }
}
