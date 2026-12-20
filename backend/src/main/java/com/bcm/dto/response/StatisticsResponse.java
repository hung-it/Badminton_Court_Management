package com.bcm.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Các chỉ số thống kê gồm tổng thu, chi phí nhập và lợi nhuận theo kỳ.
 */
public record StatisticsResponse(String period, List<Row> rows, BigDecimal totalRevenue,
                                 BigDecimal totalExpense, BigDecimal totalProfit) {
    /**
     * Một mốc thống kê gồm tổng thu, chi phí nhập và lợi nhuận.
     */
    public record Row(String label, LocalDate from, LocalDate to, BigDecimal revenue,
                      BigDecimal expense, BigDecimal profit) {}
}
