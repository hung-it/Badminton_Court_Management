package com.bcm.service;

import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * So sánh chữ ký thanh toán để kiểm tra dữ liệu nhận từ nhà cung cấp.
 */
final class PaymentSignature {
    /**
     * Hàm khởi tạo nội bộ dùng để giới hạn cách tạo đối tượng của lớp này.
     */
    private PaymentSignature() { }

    /**
     * So sánh chữ ký nhận được và chữ ký tính lại từ dữ liệu thanh toán.
     */
    static boolean matches(String expected, String supplied) {
        if (supplied == null || supplied.length() != expected.length()
                || !supplied.matches("[0-9a-fA-F]+")) { return false; }
        return MessageDigest.isEqual(HexFormat.of().parseHex(expected), HexFormat.of().parseHex(supplied));
    }
}
