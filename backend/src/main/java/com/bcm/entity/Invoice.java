package com.bcm.entity;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Ánh xạ hóa đơn bán lẻ hoặc hóa đơn kết toán sân. Lưu tiền sân, tiền hàng, giảm giá và số tiền đã chốt.
 */
@Entity
@Table(name = "invoices")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class Invoice extends BaseEntity {

    /**
     * Lượt đặt sân đi kèm hóa đơn nếu giao dịch liên quan đến sân.
     */
    @Column(name = "booking_id")
    private UUID bookingId;

    /**
     * Hồ sơ khách gắn với hóa đơn, dùng để tra cứu lịch sử và báo cáo.
     */
    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "promotion_id")
    private UUID promotionId;

    /**
     * Mã quy tắc giảm giá đã ghi nhận để đối chiếu ưu đãi của hóa đơn.
     */
    @Column(name="applied_discount_rule_id")
    private UUID appliedDiscountRuleId;

    // Tóm tắt khi chỉ có một phương thức thanh toán, có thể để trống. Nếu có nhiều phương thức, đọc từ các phiếu thu.
    @Column(name = "payment_method", length = 50)
    private String paymentMethod;

    /**
     * Số điện thoại người mua được ghi lại theo giao dịch.
     */
    @Column(name="buyer_phone",length=20)
    private String buyerPhone;
    /**
     * Khóa nhận diện yêu cầu POS để hỗ trợ xử lý khi client gửi lại.
     */
    private UUID posRequestKey;
    /**
     * Dấu nhận dạng nội dung đơn được dùng để đối chiếu một lần gửi lại.
     */
    private String requestFingerprint;
    /**
     * Mã tài khoản đã tạo hóa đơn để theo dõi thao tác nghiệp vụ.
     */
    private UUID createdByUser;
    /**
     * Mã hóa đơn kết toán cha khi hóa đơn nháp được gộp vào hóa đơn khác.
     */
    private UUID parentInvoiceId;

    @Column(nullable = false, length = 20)
    private String status;

    /**
     * Tiền sân trước phần giảm của hóa đơn.
     */
    @Column(name = "court_fee", precision = 10, scale = 2)
    @JsonProperty("court_fee")
    private BigDecimal courtFee;

    /**
     * Tiền hàng hoặc dịch vụ trước phần giảm của hóa đơn.
     */
    @Column(name = "product_fee", nullable = false, precision = 10, scale = 2)
    @JsonProperty("product_fee")
    private BigDecimal productFee;

    /**
     * Tổng số tiền giảm được chốt khi lập hóa đơn.
     */
    @Column(name = "discount_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal discountAmount;

    /**
     * Tổng tiền chốt sau khi cộng các khoản và trừ giảm giá.
     */
    @Column(name = "total_amount", nullable = false, precision = 10, scale = 2)
    @JsonProperty("total_amount")
    private BigDecimal totalAmount;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "updated_by")
    private UUID updatedBy;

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
