package com.bcm.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Kết quả tổng hợp doanh thu để trang báo cáo hiển thị các giá trị theo kỳ.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RevenueReportResponse {

    private String period;
    private LocalDate from;
    private LocalDate to;

    @JsonProperty("court_fee")
    private BigDecimal courtFee;

    @JsonProperty("product_fee")
    private BigDecimal productFee;

    @JsonProperty("total_amount")
    private BigDecimal totalAmount;

    @JsonProperty("discount_amount")
    private BigDecimal discountAmount;

    /**
     * Đọc tiền sân qua tên trường tương thích của hợp đồng hiện tại.
     */
    public BigDecimal getCourtAmount() {
        return courtFee;
    }

    /**
     * Gán tiền sân qua tên trường tương thích của hợp đồng hiện tại.
     */
    public void setCourtAmount(BigDecimal courtAmount) {
        this.courtFee = courtAmount;
    }

    /**
     * Đọc tiền hàng qua tên trường tương thích của hợp đồng hiện tại.
     */
    public BigDecimal getProductAmount() {
        return productFee;
    }

    /**
     * Gán tiền hàng qua tên trường tương thích của hợp đồng hiện tại.
     */
    public void setProductAmount(BigDecimal productAmount) {
        this.productFee = productAmount;
    }
}
