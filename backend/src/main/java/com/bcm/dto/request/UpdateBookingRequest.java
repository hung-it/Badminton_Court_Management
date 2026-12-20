package com.bcm.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Sân và khách hàng luôn được xác định từ lượt đặt sân đã khóa. */
public record UpdateBookingRequest(@NotNull LocalDate bookingDate,
        @NotNull @Size(min = 1, max = 48) List<@NotNull UUID> timeSlotIds) { }
