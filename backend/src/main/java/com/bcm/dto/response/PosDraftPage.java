package com.bcm.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Trang hóa đơn nháp tại quầy, gồm nội dung từng đơn và thông tin phân trang.
 */
public record PosDraftPage(List<Draft> content, int page, int size, long totalElements, long totalPages) {
    /**
     * Tóm tắt một hóa đơn nháp dùng để tra cứu hoặc xử lý tiếp tại quầy.
     */
    public record Draft(UUID id, UUID bookingId, String customerName, UUID createdByUser,
                        String createdByName, LocalDateTime createdAt, BigDecimal totalAmount, List<Item> items) { }
    /**
     * Dòng mặt hàng và số lượng của một hóa đơn nháp.
     */
    public record Item(UUID productId, String productName, int quantity, BigDecimal unitPrice,
                       BigDecimal discountAmount, BigDecimal lineAmount) { }
}
