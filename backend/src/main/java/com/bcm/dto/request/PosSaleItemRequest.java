package com.bcm.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * Sản phẩm và số lượng mà nhân viên chọn cho một dòng bán hàng tại quầy.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PosSaleItemRequest {

    @NotNull
    private UUID productId;

    @NotNull
    @Positive
    private Integer quantity;
}