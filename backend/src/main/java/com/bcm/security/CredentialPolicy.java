package com.bcm.security;

import com.bcm.exception.BadRequestException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Quy tắc chung cho thông tin xác thực mới. Các mật khẩu đã băm vẫn hợp lệ. */
public final class CredentialPolicy {
    /**
     * Hàm khởi tạo nội bộ dùng để giới hạn cách tạo đối tượng của lớp này.
     */
    private CredentialPolicy() {}

    /**
     * Chuẩn hóa email đăng nhập và kiểm tra dữ liệu đầu vào trước khi tìm hoặc lưu tài khoản.
     */
    public static String email(String value) {
        return value.strip().toLowerCase(Locale.ROOT);
    }

    /**
     * Kiểm tra mật khẩu mới theo yêu cầu độ dài và nội dung áp dụng cho tài khoản.
     */
    public static void requireNewPassword(String value) {
        if (value == null
                || value.isBlank()
                || value.length() < 8
                || value.length() > 72
                || value.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new BadRequestException(
                    "Mật khẩu mới phải có ít nhất 8 ký tự và không quá 72 byte UTF-8.");
    }

    /**
     * Kiểm tra trường mật khẩu hiện tại trước bước xác minh thông tin đăng nhập.
     */
    public static void requireCurrentPassword(String value) {
        if (value == null || value.isBlank() || value.length() > 100)
            throw new BadRequestException("Mật khẩu hiện tại không hợp lệ.");
    }
}
