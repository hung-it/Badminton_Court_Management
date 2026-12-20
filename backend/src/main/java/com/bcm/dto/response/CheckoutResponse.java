package com.bcm.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Dữ liệu kết toán sân tại quầy, gồm hóa đơn, các khoản đã thu, số còn phải thu và trạng thái xử lý.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheckoutResponse {

    private UUID bookingId;
    private UUID invoiceId;

    @JsonProperty("court_fee")
    private BigDecimal courtFee;

    @JsonProperty("product_fee")
    private BigDecimal productFee;

    @JsonProperty("discount_amount")
    private BigDecimal discountAmount;

    @JsonProperty("total_amount")
    private BigDecimal totalAmount;
    private BigDecimal courtDiscount;
    private BigDecimal productDiscount;
    private BigDecimal paidCourtAmount;
    // Giữ tương thích API bằng cách trả lại số tiền cần thu của lần kết toán khi yêu cầu được gửi lại.
    private BigDecimal amountDue;
    private BigDecimal collectedAmount;
    // Số tiền còn phải thu sau thao tác vừa trả về. Bằng 0 sau khi kết toán thành công.
    private BigDecimal remainingDue;
    private boolean checkoutEligible;
    private String checkoutMessage;
    private java.time.LocalDateTime latestEndAt;
    private String paymentMethod;
    private java.util.List<String> paymentMethods;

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
