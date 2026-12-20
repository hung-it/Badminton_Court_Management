package com.bcm.dto.request;

import jakarta.validation.constraints.Size;

/**
 * Dữ liệu voucher hoặc tùy chọn khuyến mãi gửi khi tính ưu đãi tiền sân.
 */
public record BookingPromotionRequest(@Size(max = 50) String code) {
    /**
     * Từ chối thuộc tính ngoài hợp đồng để backend kiểm soát dữ liệu dùng khi tính ưu đãi.
     */
    @com.fasterxml.jackson.annotation.JsonAnySetter
    public void rejectOtherFields(String field, Object ignored) {
        throw new IllegalArgumentException("Only voucher code is accepted");
    }
}
