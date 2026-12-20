package com.bcm.dto.request;

import com.bcm.entity.*;

import jakarta.validation.constraints.*;

/**
 * Tên và thông tin danh mục sản phẩm mà API nhận khi thêm hoặc sửa danh mục.
 */
public record CategoryRequest(@NotBlank @Size(max = 255) String categoryName) {}
