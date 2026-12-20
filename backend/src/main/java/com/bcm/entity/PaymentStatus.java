package com.bcm.entity;

/**
 * Các trạng thái giao dịch thanh toán dùng để nhận diện khoản đang chờ, thành công hoặc thất bại.
 */
public enum PaymentStatus {
    /**
     * Lần thử thanh toán được tạo và đang chờ kết quả.
     */
    PENDING,
    /**
     * Giao dịch đã được xác nhận thành công.
     */
    SUCCESS,
    /**
     * Lần thử thanh toán đã thất bại.
     */
    FAILED,
    /**
     * Trạng thái biểu diễn khoản thanh toán đã được hoàn.
     */
    REFUNDED
}
