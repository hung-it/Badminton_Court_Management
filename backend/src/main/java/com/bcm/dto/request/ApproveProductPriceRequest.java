package com.bcm.dto.request;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
/**
 * Dữ liệu dùng khi quản trị viên duyệt giá bán mới cho sản phẩm.
 */
public record ApproveProductPriceRequest(@NotNull @DecimalMin("0.01") @Digits(integer=8,fraction=2) BigDecimal price,
        @NotNull @Min(0) Integer version) {}
