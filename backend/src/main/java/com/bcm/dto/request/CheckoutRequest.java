package com.bcm.dto.request;

import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Dữ liệu nhân viên gửi khi xác nhận trả sân, gồm thông tin đối soát bắt buộc theo luồng kết toán.
 */
@Data
@NoArgsConstructor
public class CheckoutRequest {

    @jakarta.validation.constraints.Pattern(regexp = "(?i)CASH|VNPAY")
    private String paymentMethod;

    /**
     * Xác nhận của nhân viên về khoản tiền cần thu khi kết toán.
     */
    private boolean paymentConfirmed;

    /**
     * Số tiền mà frontend đã hiển thị để backend phát hiện thay đổi trước lúc xác nhận.
     */
    @jakarta.validation.constraints.DecimalMin("0.00")
    private java.math.BigDecimal expectedAmountDue;

    /**
     * Khởi tạo yêu cầu theo nhóm trường được hỗ trợ bởi overload này.
     */
    public CheckoutRequest(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }
}
