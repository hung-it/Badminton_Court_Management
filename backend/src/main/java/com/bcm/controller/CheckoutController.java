package com.bcm.controller;

import com.bcm.dto.request.CheckoutRequest;
import com.bcm.dto.response.ActiveBookingResponse;
import com.bcm.dto.response.ApiResponse;
import com.bcm.dto.response.CheckoutResponse;
import com.bcm.service.CheckoutService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Cung cấp API lịch quầy, danh sách lượt chưa kết toán, xem trước số tiền và xác nhận trả sân.
 */
@RestController
@RequestMapping("/checkout")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
public class CheckoutController {

    private final CheckoutService checkoutService;

    /**
     * Trả danh sách lượt đặt đang chờ xử lý cho nhân viên.
     */
    @GetMapping("/active-bookings")
    public ApiResponse<List<ActiveBookingResponse>> getActiveBookings() {
        return ApiResponse.success(checkoutService.getActiveBookings());
    }

    /**
     * Tra mã lượt đặt đầy đủ từ mã rút gọn nhân viên nhập.
     */
    @GetMapping("/resolve/{query}")
    public ApiResponse<UUID> resolveBookingId(@PathVariable String query) {
        return ApiResponse.success(checkoutService.resolveBookingId(query));
    }

    /**
     * Trả các khoản kết toán dự kiến trước khi nhân viên xác nhận trả sân.
     */
    @GetMapping("/{bookingIdentifier}")
    public ApiResponse<CheckoutResponse> preview(@PathVariable String bookingIdentifier) {
        UUID bookingId = checkoutService.resolveBookingId(bookingIdentifier);
        return ApiResponse.success(checkoutService.preview(bookingId));
    }

    /**
     * Nhận thao tác trả sân và chuyển yêu cầu xác nhận cho dịch vụ kết toán.
     */
    @PostMapping("/{bookingIdentifier}")
    @io.swagger.v3.oas.annotations.Operation(summary="Checkout booking", description="Allowed for valid bookings, including future bookings/before start and early departure; original booked court fee is retained. Staff-confirmed manual CASH or VNPAY for any remaining amount; paymentConfirmed and expectedAmountDue required when collecting. Booking ID makes retries idempotent. Requires a verified court receipt; PAID invoice and COMPLETED booking commit atomically with the same booking row lock used by automatic checkout.")
    public ResponseEntity<ApiResponse<CheckoutResponse>> checkout(
            @PathVariable String bookingIdentifier,
            @Valid @RequestBody CheckoutRequest request) {
        UUID bookingId = checkoutService.resolveBookingId(bookingIdentifier);
        return ResponseEntity.ok(checkoutService.checkout(bookingId, request));
    }
}
