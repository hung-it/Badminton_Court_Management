package com.bcm.entity;
/**
 * Các phương thức thanh toán được mô hình hóa trong dữ liệu giao dịch.
 */
public enum PaymentMethod {
    /**
     * Khoản thu tiền mặt được ghi nhận tại quầy.
     */
    CASH,
    /**
     * Khoản thanh toán được ghi nhận qua VNPay hoặc theo luồng đối soát được hỗ trợ.
     */
    VNPAY,
    // Chỉ dùng để đọc lịch sử đã được bảo vệ. Các điểm tiếp nhận thanh toán từ chối phương thức này.
    /**
     * Giá trị tương thích với lịch sử chuyển khoản. Việc hỗ trợ giao dịch mới phụ thuộc nghiệp vụ thanh toán.
     */
    BANK_TRANSFER
}
