package com.bcm.dto.request;

import jakarta.validation.constraints.*;

/** Chỉ nhận các trường hồ sơ người dùng tự sửa. Không cho sửa định danh hoặc thông tin xác thực. */
public record UpdateProfileRequest(
        @NotBlank @Size(max=255) String fullName,
        @NotBlank @Pattern(regexp="[+0-9][0-9 .-]{7,19}") String phone,
        @Size(max=2000) String address) { }
