package com.bcm.dto.response;

import java.time.Instant;
import java.time.LocalDate;

/** Thời điểm hiện tại do máy chủ công bố để chọn khung giờ tương lai, độc lập với giờ và múi giờ của thiết bị khách. */
public record BookingClockResponse(Instant serverTime, String timeZone, LocalDate today, long holdDurationSeconds) { }
