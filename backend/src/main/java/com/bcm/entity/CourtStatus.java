package com.bcm.entity;

/**
 * Các trạng thái vận hành quyết định sân có được dùng để nhận lượt đặt hay không.
 */
public enum CourtStatus {
    /**
     * Sân có thể xuất hiện trong danh mục đặt và nhận lượt mới nếu khung giờ trống.
     */
    AVAILABLE,
    /**
     * Sân đang bảo trì, không nhận lượt đặt mới.
     */
    MAINTENANCE,
    /**
     * Sân đã đóng, không xuất hiện trong danh sách có thể đặt.
     */
    CLOSED
}
