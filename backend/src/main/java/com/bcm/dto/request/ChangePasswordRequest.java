package com.bcm.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Mật khẩu hiện tại và mật khẩu mới do chủ tài khoản gửi để xác nhận đổi mật khẩu.
 */
public record ChangePasswordRequest(
        @NotBlank @Size(max=100) String currentPassword,
        @NotBlank @Size(min=8,max=72) String newPassword) {}
