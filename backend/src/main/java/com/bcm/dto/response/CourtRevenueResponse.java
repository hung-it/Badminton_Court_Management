package com.bcm.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public record CourtRevenueResponse(LocalDate from, LocalDate to, List<Row> courts,
                                   BigDecimal totalRevenue, BigDecimal unallocatedRevenue,
                                   int page, int totalPages, long totalElements,
                                   List<String> districts, List<TimeWindow> timeSlots) {
    public record Row(UUID courtId, int courtCode, String courtName, String branchName,
                      String district, boolean archived, BigDecimal revenue) {}
    public record TimeWindow(LocalTime startTime, LocalTime endTime) {}
}
