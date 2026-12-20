package com.bcm.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/**
 * Kết quả lịch trống gồm sân, các khung có thể đặt và giá dùng để trình bày cho khách.
 */
@Getter
@AllArgsConstructor
public class AvailabilityResponse {

    private final LocalDate date;
    private final List<CourtAvailability> courts;

    /**
     * Thông tin một sân và tập khung giờ được trả cho bộ lọc lịch trống.
     */
    @Getter
    @AllArgsConstructor
    public static class CourtAvailability {
        private final UUID courtId;
        private final Integer courtNumber;
        private final String name;
        private final List<SlotAvailability> slots;
    }

    /**
     * Trạng thái đặt được và dữ liệu giá của một khung giờ trên sân.
     */
    @Getter
    @AllArgsConstructor
    public static class SlotAvailability {
        private final UUID timeSlotId;
        private final LocalTime startTime;
        private final LocalTime endTime;
        private final BigDecimal priceMultiplier;
        @Schema(description = "Server preview: court base price times slot multiplier, HALF_UP scale 2. Booking recalculates and snapshots this amount.")
        private final BigDecimal price;

        @Schema(description = "True only when the slot starts strictly after server time in Asia/Ho_Chi_Minh "
                + "and no booking detail occupies it. Equality is already started. Persisted details block "
                + "regardless of header status or expiry. Historical templates remain readable; this is not a reservation.")
        private final boolean available;

        @Schema(description = "Same persisted occupancy for every customer. HELD = PENDING detail; BOOKED = confirmed booking; BLOCKED = retained detail of an inactive booking; AVAILABLE = no detail and future start; PAST = no detail but already started.", allowableValues = {"AVAILABLE", "HELD", "BOOKED", "BLOCKED", "PAST"})
        private final String occupancy;
    }
}
