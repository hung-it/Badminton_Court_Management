package com.bcm.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Mặt hàng, số lượng và đơn giá nhập của một dòng trong phiếu nhập.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ImportOrderDetailRequest {

    @NotNull
    private UUID productId;

    @NotNull
    @Positive
    private Integer quantity;

    @NotNull
    @DecimalMin(value = "0.0", inclusive = true)
    private BigDecimal importPrice;
}