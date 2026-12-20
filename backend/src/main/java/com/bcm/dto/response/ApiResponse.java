package com.bcm.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * ApiResponse - Cấu trúc chuẩn cho phản hồi API
 *
 * Các endpoint dùng cùng cấu trúc phản hồi.
 *
 * Ví dụ phản hồi thành công
 * {
 *   "success": true,
 *   "message": "User created successfully",
 *   "data": { ... },
 *   "timestamp": "2026-10-03T20:30:00"
 * }
 *
 * Ví dụ phản hồi lỗi
 * {
 *   "success": false,
 *   "message": "User not found",
 *   "data": null,
 *   "timestamp": "2026-10-03T20:30:00"
 * }
 *
 * @param <T> Kiểu dữ liệu trong phản hồi
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiResponse<T> {

    /**
     * Trạng thái xử lý yêu cầu.
     * true là thành công, false là lỗi.
     */
    private boolean success;

    /**
     * Thông báo mô tả kết quả.
     */
    private String message;

    /**
     * Dữ liệu trả về, có thể là đối tượng, danh sách hoặc null.
     */
    private T data;

    /**
     * Thời điểm tạo phản hồi.
     */
    private LocalDateTime timestamp;

    // ==========================================
    // Các phương thức tĩnh tạo phản hồi thành công.
    // ==========================================

    /**
     * Phản hồi thành công kèm dữ liệu.
     */
    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(true, "Success", data, LocalDateTime.now());
    }

    /**
     * Phản hồi thành công kèm thông báo tùy chọn và dữ liệu.
     */
    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(true, message, data, LocalDateTime.now());
    }

    /**
     * Phản hồi thành công không kèm dữ liệu, ví dụ khi xóa thành công.
     */
    public static <T> ApiResponse<T> success(String message) {
        return new ApiResponse<>(true, message, null, LocalDateTime.now());
    }

    // ==========================================
    // Các phương thức tĩnh tạo phản hồi lỗi.
    // ==========================================

    /**
     * Phản hồi lỗi kèm thông báo.
     */
    public static <T> ApiResponse<T> error(String message) {
        return new ApiResponse<>(false, message, null, LocalDateTime.now());
    }

    /**
     * Phản hồi lỗi kèm thông báo và chi tiết lỗi.
     */
    public static <T> ApiResponse<T> error(String message, T errorDetails) {
        return new ApiResponse<>(false, message, errorDetails, LocalDateTime.now());
    }
}
