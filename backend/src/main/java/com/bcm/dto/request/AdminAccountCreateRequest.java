package com.bcm.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

/**
 * Dữ liệu quản trị viên gửi để tạo tài khoản, gồm thông tin đăng nhập, vai trò và hồ sơ cần tạo.
 */
public record AdminAccountCreateRequest(
        @NotBlank @Size(max = 255) String fullName,
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Pattern(regexp = "[+0-9][0-9 .-]{7,19}") String phone,
        @Size(max = 2000) String address,
        @NotBlank @Size(min = 8, max = 72) @Schema(accessMode = Schema.AccessMode.WRITE_ONLY)
                String password,
        @NotBlank
                @Pattern(
                        regexp = "STAFF|CUSTOMER",
                        message = "Chỉ được chọn Thu ngân hoặc Khách hàng.")
                @Schema(allowableValues = {"STAFF", "CUSTOMER"})
                String role) {
    /**
     * Tạo chuỗi đọc log đã giới hạn trường hiển thị để tránh lộ mật khẩu.
     */
    @Override
    public String toString() {
        return "AdminAccountCreateRequest[role=" + role + "]";
    }
}
