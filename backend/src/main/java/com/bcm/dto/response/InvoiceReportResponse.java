package com.bcm.dto.response;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import java.util.UUID;

/**
 * Các cấu trúc phản hồi phục vụ tra cứu hóa đơn, thông tin chi tiết và các khoản thu.
 */
public record InvoiceReportResponse(Summary invoice, List<Item> items, List<CourtLine> courts, List<Receipt> receipts,
        UUID createdBy, UUID createdByUser, String creatorName) {
    /**
     * Khởi tạo phản hồi từ các giá trị thành phần, dùng giá trị mặc định cho trường không nhận qua overload này.
     */
    public InvoiceReportResponse(Summary invoice, List<Item> items, List<CourtLine> courts, List<Receipt> receipts,
            UUID createdBy, UUID createdByUser) {
        this(invoice, items, courts, receipts, createdBy, createdByUser, null);
    }
    /**
     * Khởi tạo phản hồi từ các giá trị thành phần, dùng giá trị mặc định cho trường không nhận qua overload này.
     */
    public InvoiceReportResponse(Summary invoice, List<Item> items, List<CourtLine> courts) {
        this(invoice, items, courts, List.of(), null, null, null);
    }
    /**
     * Thông tin phiếu thu hiển thị trong chi tiết hóa đơn.
     */
    public record Receipt(UUID id,String target,String method,String source,String status,BigDecimal amount,
        UUID confirmedBy,UUID confirmedByUser,String actorName,LocalDateTime confirmedAt) {}
    /**
     * Thông tin tóm tắt của một hóa đơn dùng trong bộ lọc và danh sách báo cáo.
     */
    public record Summary(UUID id, UUID bookingId, String customerName, LocalDateTime createdAt,
            String paymentMethod, BigDecimal courtFee, BigDecimal productFee,
            BigDecimal discountAmount, BigDecimal totalAmount, String invoiceStatus, String bookingStatus, List<String> paymentMethods,
            UUID customerId, String customerPhone, String customerEmail) {
        /**
         * Khởi tạo phản hồi từ các giá trị thành phần, dùng giá trị mặc định cho trường không nhận qua overload này.
         */
        public Summary(UUID id, UUID bookingId, String customerName, LocalDateTime createdAt,
                String paymentMethod, BigDecimal courtFee, BigDecimal productFee,
                BigDecimal discountAmount, BigDecimal totalAmount, String invoiceStatus, String bookingStatus, List<String> paymentMethods,
                UUID customerId, String customerPhone) {
            this(id, bookingId, customerName, createdAt, paymentMethod, courtFee, productFee,
                 discountAmount, totalAmount, invoiceStatus, bookingStatus, paymentMethods, customerId, customerPhone, null);
        }
    }
    /**
     * Một dòng hàng hóa hoặc dịch vụ trong chi tiết hóa đơn.
     */
    public record Item(UUID productId, String name, int quantity, BigDecimal unitPrice,
            BigDecimal discountAmount, String promotionName, BigDecimal totalAmount, String productType) {}
    /**
     * Dòng tiền sân theo khung chơi và giá đã chốt trên lịch sân.
     */
    public record CourtLine(String name, LocalDate date, LocalTime startTime, LocalTime endTime, BigDecimal price) {}
    /**
     * Trang kết quả tra cứu hóa đơn theo bộ lọc và thông tin phân trang.
     */
    public record History(List<Summary> invoices, int page, int totalPages, long totalElements) {}
}
