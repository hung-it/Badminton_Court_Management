package com.bcm.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/**
 * Kết quả phân trang doanh thu theo sân, gồm doanh thu từng sân và dữ liệu cho bộ lọc.
 */
public record CourtRevenueResponse(LocalDate from, LocalDate to, List<Row> courts,
                                   BigDecimal totalRevenue, BigDecimal unallocatedRevenue,
                                   int page, int totalPages, long totalElements,
                                   List<String> districts, List<TimeWindow> timeSlots) {
    /**
     * Một dòng báo cáo chứa sân, chi nhánh, khu vực, trạng thái lưu trữ và doanh thu của sân.
     */
    public record Row(UUID courtId, int courtCode, String courtName, String branchName,
                      String district, boolean archived, BigDecimal revenue) {}
    /**
     * Cặp giờ bắt đầu và kết thúc dùng làm tùy chọn lọc doanh thu sân.
     */
    public record TimeWindow(LocalTime startTime, LocalTime endTime) {}
}
