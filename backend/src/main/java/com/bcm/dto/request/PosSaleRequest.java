package com.bcm.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Dữ liệu bán hoặc báo giá tại quầy, gồm người mua, hàng hóa, lượt đặt liên quan và cách thanh toán.
 */
@Data
@NoArgsConstructor
public class PosSaleRequest {

    private UUID customerId;

    @jakarta.validation.constraints.Pattern(regexp = "[+0-9][0-9 .-]{7,19}")
    private String customerPhone;

    private UUID bookingId;

    private UUID staffId;

    @jakarta.validation.constraints.Pattern(
            regexp = "(?i)CASH|VNPAY",
            message = "Payment method must be CASH or VNPAY")
    private String paymentMethod;

    /**
     * Khóa do client gửi để nhận diện lần gửi lại cùng yêu cầu bán hàng.
     */
    private UUID idempotencyKey;
    private boolean paymentConfirmed;

    /**
     * Tổng tiền phía giao diện đã xác nhận để dịch vụ đối chiếu khi tính lại báo giá.
     */
    @jakarta.validation.constraints.DecimalMin("0.00")
    private BigDecimal expectedTotal;

    @JsonProperty("court_fee")
    private BigDecimal courtFee = BigDecimal.ZERO;

    @JsonProperty("discount_amount")
    private BigDecimal discountAmount = BigDecimal.ZERO;

    /**
     * Đọc tiền sân qua tên thuộc tính tương thích ở các luồng POS hiện hành.
     */
    public BigDecimal getCourtAmount() {
        return courtFee;
    }

    /**
     * Gán tiền sân qua tên thuộc tính tương thích mà yêu cầu POS có thể sử dụng.
     */
    public void setCourtAmount(BigDecimal courtAmount) {
        this.courtFee = courtAmount;
    }

    @Valid @NotEmpty private List<PosSaleItemRequest> items;

    @jakarta.validation.constraints.Size(max = 50)
    private String promotionCode;

    /**
     * Khởi tạo yêu cầu theo nhóm trường được hỗ trợ bởi overload này.
     */
    public PosSaleRequest(
            UUID customerId,
            UUID bookingId,
            UUID staffId,
            String paymentMethod,
            BigDecimal courtFee,
            BigDecimal discountAmount,
            List<PosSaleItemRequest> items,
            String promotionCode) {
        this.customerId = customerId;
        this.bookingId = bookingId;
        this.staffId = staffId;
        this.paymentMethod = paymentMethod;
        this.courtFee = courtFee;
        this.discountAmount = discountAmount;
        this.items = items;
        this.promotionCode = promotionCode;
    }

    /**
     * Khởi tạo yêu cầu theo nhóm trường được hỗ trợ bởi overload này.
     */
    public PosSaleRequest(
            UUID customerId,
            UUID bookingId,
            UUID staffId,
            String paymentMethod,
            BigDecimal courtFee,
            BigDecimal discountAmount,
            List<PosSaleItemRequest> items) {
        this(customerId, bookingId, staffId, paymentMethod, courtFee, discountAmount, items, null);
    }
}
