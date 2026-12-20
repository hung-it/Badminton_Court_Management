package com.bcm.dto.request;

import com.bcm.entity.*;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Các trường quản trị viên nhập khi tạo hoặc cập nhật một sân của cơ sở.
 */
public record CourtRequest(
        @NotNull @Min(1) Integer courtNumber,
        @NotBlank @Size(max = 255) String name,
        @NotNull CourtType type,
        @NotNull CourtStatus status,
        @NotNull @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal basePrice,
        @Size(max = 150) @Pattern(regexp = "[^\\p{Cntrl}]*") String district,
        @Size(max = 500) @Pattern(regexp = "[^\\p{Cntrl}]*") String address,
        UUID branchId) {
    /**
     * Khởi tạo yêu cầu theo nhóm trường được hỗ trợ bởi overload này.
     */
    public CourtRequest(Integer courtNumber, String name, CourtType type, CourtStatus status,
                        BigDecimal basePrice, String district, String address) {
        this(courtNumber, name, type, status, basePrice, district, address, null);
    }
    // Giữ tương thích mã nguồn với bên gọi đã có, vốn có thể bỏ qua địa chỉ không bắt buộc.
    /**
     * Khởi tạo yêu cầu theo nhóm trường được hỗ trợ bởi overload này.
     */
    public CourtRequest(Integer courtNumber, String name, CourtType type, CourtStatus status,
                        BigDecimal basePrice, String district) {
        this(courtNumber, name, type, status, basePrice, district, null);
    }
}
