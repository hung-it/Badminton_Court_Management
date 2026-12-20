package com.bcm.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Dữ liệu tóm tắt các lượt đang xử lý tại quầy, gồm thông tin liên hệ, trạng thái và các khoản tiền cần theo dõi.
 */
public record ActiveBookingResponse(
        UUID bookingId,
        String shortId,
        String status,
        String customerName,
        String customerPhone,
        BigDecimal courtFee,
        BigDecimal finalAmount,
        String courtDetails,
        LocalDateTime createdAt,
        java.util.List<Schedule> courtSchedules
) {
    /**
     * Thông tin lịch chơi của một sân để hiển thị trong danh sách lượt đặt tại quầy.
     */
    public record Schedule(UUID courtId, Integer courtNumber, String courtName,
                           java.time.LocalDate bookingDate, java.time.LocalTime startTime, java.time.LocalTime endTime) { }
}

