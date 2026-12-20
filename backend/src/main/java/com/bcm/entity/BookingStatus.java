package com.bcm.entity;

/**
 * Các trạng thái của lượt đặt trong vòng đời giữ chỗ, thanh toán, hết hạn và kết toán.
 */
public enum BookingStatus {
    /**
     * Khung đang được giữ cho lượt đặt trong thời hạn cho phép thanh toán.
     */
    PENDING,
    /**
     * Lượt đặt đã được đánh dấu thanh toán. Các nghiệp vụ thu tiền vẫn đối chiếu phiếu thu.
     */
    PAID,
    /**
     * Lượt đặt đã hoàn tất và đã xử lý kết toán.
     */
    COMPLETED,
    /**
     * Lượt giữ chỗ đã hết hạn và không còn được tiếp tục thanh toán bình thường.
     */
    EXPIRED
}
