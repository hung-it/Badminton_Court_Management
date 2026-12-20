package com.bcm.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Dữ liệu đặt sân do khách gửi, gồm danh tính khách, thông tin cơ sở và các khung giờ đã chọn.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateBookingRequest {
    /**
     * Mã hồ sơ khách gửi từ frontend. Backend đối chiếu với danh tính được xác thực trước khi tạo.
     */
    @NotNull
    @Schema(description = "Own customers.id consistency assertion; must match the authenticated CUSTOMER profile or return 403")
    private UUID customerId;

    /**
     * Các sân, ngày chơi và khung giờ mà khách muốn đặt trong cùng một yêu cầu.
     */
    @NotEmpty
    @Valid
    private List<@NotNull Detail> details;

    /**
     * Mã cơ sở để đối chiếu tính nhất quán của nhóm sân được chọn.
     */
    @Schema(description = "Optional branch assertion. Every detail must belong to this active branch. Existing legacy requests remain supported.")
    private UUID branchId;

    /**
     * Tham chiếu lượt giữ chỗ trước để kiểm tra quyền khi chọn lại lịch.
     */
    @Schema(description = "Optional legacy ownership assertion for a booking left at checkout. Never releases, renews or reuses that booking. Existing occupied slots conflict, including the owner's slots; the scheduled release runs independently.")
    private UUID replacesBookingId;

    /**
     * Khởi tạo yêu cầu theo nhóm trường được hỗ trợ bởi overload này.
     */
    public CreateBookingRequest(UUID customerId, List<Detail> details, UUID branchId) {
        this.customerId = customerId;
        this.details = details;
        this.branchId = branchId;
    }

    /**
     * Khởi tạo yêu cầu theo nhóm trường được hỗ trợ bởi overload này.
     */
    public CreateBookingRequest(UUID customerId, List<Detail> details) {
        this.customerId = customerId;
        this.details = details;
    }

    /**
     * Sân, ngày chơi và khung giờ mà khách chọn trong một dòng yêu cầu đặt sân.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(name = "CreateBookingDetail")
    public static class Detail {
        @NotNull
        private LocalDate bookingDate;
        @NotNull
        private UUID courtId;
        @NotNull
        private UUID timeSlotId;
    }
}
