package com.bcm.dto.response;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Kết quả báo giá tại quầy gồm tiền hàng, ưu đãi và số tiền sau giảm.
 */
public record PosQuoteResponse(BigDecimal productFee, BigDecimal courtFee, BigDecimal discountAmount,
        BigDecimal totalAmount, List<Line> lines, String promotionName, String promotionCode) {
    /**
     * Khởi tạo phản hồi từ các giá trị thành phần, dùng giá trị mặc định cho trường không nhận qua overload này.
     */
    public PosQuoteResponse(BigDecimal productFee, BigDecimal courtFee, BigDecimal discountAmount,
            BigDecimal totalAmount, List<Line> lines) {
        this(productFee, courtFee, discountAmount, totalAmount, lines, null, null);
    }
    /**
     * Dòng báo giá của một sản phẩm hoặc dịch vụ với số lượng, đơn giá và mức giảm.
     */
    public record Line(UUID productId, String name, int quantity, BigDecimal unitPrice,
            BigDecimal grossAmount, BigDecimal discountAmount, BigDecimal totalAmount,
            UUID promotionId, String promotionName, BigDecimal discountPercent) {}
}
