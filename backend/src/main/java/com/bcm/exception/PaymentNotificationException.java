package com.bcm.exception;

/**
 * Biểu thị callback thanh toán không hợp lệ hoặc không thể đối soát với dữ liệu hiện tại.
 */
public class PaymentNotificationException extends RuntimeException {
    /**
     * Các lý do thông báo thanh toán không hợp lệ dùng để chọn phản hồi gửi về cổng.
     */
    public enum Reason {
        INVALID_SIGNATURE,
        INVALID_DATA,
        UNKNOWN_REFERENCE,
        UNAVAILABLE
    }

    private final Reason reason;

    /**
     * Khởi tạo ngoại lệ với thông tin mà bộ xử lý lỗi dùng để tạo phản hồi.
     */
    public PaymentNotificationException(Reason reason) {
        super("Payment notification rejected: " + reason);
        this.reason = reason;
    }

    /**
     * Trả nhóm lý do từ chối để luồng callback chuyển thành mã phản hồi cho nhà cung cấp.
     */
    public Reason getReason() {
        return reason;
    }
}
