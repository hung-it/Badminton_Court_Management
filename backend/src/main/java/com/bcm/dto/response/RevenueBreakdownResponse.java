package com.bcm.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Dữ liệu biểu đồ và bảng doanh thu theo kỳ, cơ cấu doanh thu và phương thức thanh toán.
 */
public record RevenueBreakdownResponse(
        String period,
        int year,
        List<Period> periods,
        List<Integer> availableYears,
        List<StaffRow> staff,
        List<CustomerRow> customers,
        List<ProductRow> products,
        List<ProductDetailRow> productDetails,
        List<CourtRow> courts,
        List<PeriodDetail> details) {

    /**
     * Một kỳ thời gian cùng số tiền để tạo trục dữ liệu báo cáo.
     */
    public record Period(String key, String label, LocalDate from, LocalDate to) {}

    /**
     * Doanh thu được gộp theo nhân viên thực hiện giao dịch.
     */
    public record StaffRow(UUID staffId, String staffName, Map<String, BigDecimal> values, BigDecimal total) {}

    /**
     * Doanh thu được gộp theo khách hàng phát sinh hóa đơn.
     */
    public record CustomerRow(UUID customerId, String customerName, Map<String, BigDecimal> values, BigDecimal total) {}

    /**
     * Doanh thu được gộp theo mặt hàng hoặc dịch vụ có trên hóa đơn.
     */
    public record ProductRow(UUID productId, String productName, Map<String, BigDecimal> quantities,
                             Map<String, BigDecimal> values, BigDecimal totalQuantity, BigDecimal total) {}

    /**
     * Dòng phân tích doanh thu ở mức chi tiết của sản phẩm.
     */
    public record ProductDetailRow(UUID productId, String productName, UUID staffId, String staffName,
                                   UUID customerId, String customerName, Map<String, BigDecimal> quantities,
                                   Map<String, BigDecimal> values, BigDecimal totalQuantity, BigDecimal total) {}

    /**
     * Phần doanh thu tiền sân được gộp theo sân.
     */
    public record CourtRow(UUID courtId, String courtName, Map<String, BigDecimal> values, BigDecimal total) {}

    /**
     * Chi tiết cơ cấu doanh thu các đối tượng trong một kỳ đã chọn.
     */
    public record PeriodDetail(String periodKey, String label, List<ProductDetailRow> products,
                               BigDecimal productTotal, List<CourtRow> courts, BigDecimal courtTotal,
                               BigDecimal invoiceTotal) {}
}
