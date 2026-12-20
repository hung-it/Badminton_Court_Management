package com.bcm.controller;

import com.bcm.dto.response.ApiResponse;
import com.bcm.service.MasterDataService;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * Cung cấp danh mục công khai cần cho web đặt sân và hiển thị các chương trình khuyến mãi.
 */
@RestController
@RequestMapping("/public")
@RequiredArgsConstructor
public class PublicCatalogController {
    private final MasterDataService service;
    private final com.bcm.service.BranchService branchService;
    private final com.bcm.service.AvailabilityService availabilityService;
    private final java.time.Clock bookingExpirationClock;
    @org.springframework.beans.factory.annotation.Value("${booking.hold-duration}")
    private java.time.Duration holdDuration;

    /**
     * Trả lịch trống công khai để khách có thể xem các khung trước khi đăng nhập.
     */
    @GetMapping("/availability")
    @io.swagger.v3.oas.annotations.Operation(summary = "Browse court availability and per-slot server prices", description = "Public aggregate grid only; exposes no customer or booking identifiers. Dates use Asia/Ho_Chi_Minh. Booking rechecks availability and prices under locks.")
    public ApiResponse<com.bcm.dto.response.AvailabilityResponse> availability(
            @RequestParam @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate date,
            @RequestParam(required = false) UUID courtId) {
        return ApiResponse.success(availabilityService.getAvailability(date, courtId));
    }

    /**
     * Trả mốc thời gian của máy chủ để web đặt sân hiển thị trạng thái theo cùng đồng hồ.
     */
    @GetMapping("/booking-clock")
    @io.swagger.v3.oas.annotations.Operation(summary = "Read the authoritative booking clock", description = "Slot starts must be strictly after server time in Asia/Ho_Chi_Minh; equality is already started. Does not change master templates or booking history.")
    public ApiResponse<com.bcm.dto.response.BookingClockResponse> bookingClock() {
        var instant = bookingExpirationClock.instant();
        return ApiResponse.success(new com.bcm.dto.response.BookingClockResponse(instant, "Asia/Ho_Chi_Minh",
                java.time.LocalDate.ofInstant(instant, java.time.ZoneId.of("Asia/Ho_Chi_Minh")),holdDuration.getSeconds()));
    }

    /**
     * Trả danh mục sân có thể hiển thị cho khách.
     */
    @GetMapping("/courts")
    public ApiResponse<?> courts(@RequestParam(required = false) UUID branchId) {
        return ApiResponse.success(
                (branchId == null ? service.courts() : branchService.courts(branchId)).stream()
                        .filter(c -> (c.getStatus() == com.bcm.entity.CourtStatus.AVAILABLE || c.getStatus() == com.bcm.entity.CourtStatus.MAINTENANCE)
                                && (c.getBranchId() == null || branchService.isBranchActive(c.getBranchId()))
                                && c.getBasePrice().signum() > 0)
                        .map(c -> {
                            Map<String, Object> court = new LinkedHashMap<>();
                            court.put("id", c.getId());
                            court.put("courtNumber", c.getCourtNumber());
                            court.put("courtCode", c.getCourtCode());
                            court.put("name", c.getName());
                            court.put("type", c.getType());
                            court.put("status", c.getStatus());
                            court.put("basePrice", c.getBasePrice());
                            court.put("district", c.getDistrict());
                            court.put("address", c.getAddress());
                            court.put("branchId", c.getBranchId());
                            court.put("branchCourtNumber", c.getBranchCourtNumber());
                            return court;
                        })
                        .toList());
    }

    /**
     * Trả các cơ sở có thể xuất hiện trên trang đặt sân.
     */
    @GetMapping("/branches")
    @io.swagger.v3.oas.annotations.Operation(summary = "List active branches and active court counts")
    public ApiResponse<java.util.List<com.bcm.dto.response.BranchResponse>> branches() {
        return ApiResponse.success(branchService.list());
    }

    /**
     * Trả danh sách sân thuộc cơ sở được chọn trên web khách.
     */
    @GetMapping("/branches/{branchId}/courts")
    @io.swagger.v3.oas.annotations.Operation(summary = "List active courts in an active branch; availability remains date/slot specific")
    public ApiResponse<?> branchCourts(@PathVariable UUID branchId) {
        return courts(branchId);
    }

    /**
     * Trả danh mục khung giờ dùng cho giao diện công khai.
     */
    @GetMapping("/time-slots")
    public ApiResponse<?> slots() {
        return ApiResponse.success(
                service.slots().stream()
                        .map(
                                s ->
                                        Map.of(
                                                "id",
                                                s.getId(),
                                                "startTime",
                                                s.getStartTime(),
                                                "endTime",
                                                s.getEndTime(),
                                                "priceMultiplier",
                                                s.getPriceMultiplier()))
                        .toList());
    }

    /**
     * Trả các nhóm hàng hóa hoặc dịch vụ công khai.
     */
    @GetMapping("/categories")
    public ApiResponse<?> categories() {
        return ApiResponse.success(
                service.categories().stream()
                        .map(c -> Map.of("id", c.getId(), "categoryName", c.getCategoryName()))
                        .toList());
    }

    /**
     * Trả danh sách sản phẩm hoặc dịch vụ công khai theo bộ lọc áp dụng.
     */
    @GetMapping("/products")
    public ApiResponse<?> products(@RequestParam(required = false) UUID categoryId) {
        return ApiResponse.success(
                service.products().stream()
                        .filter(p -> categoryId == null || p.getCategoryId().equals(categoryId))
                        .map(
                                p ->
                                        Map.of(
                                                "id",
                                                p.getId(),
                                                "categoryId",
                                                p.getCategoryId(),
                                                "name",
                                                p.getName(),
                                                "type",
                                                p.getType(),
                                                "unit",
                                                p.getUnit(),
                                                "price",
                                                p.getPrice()))
                        .toList());
    }

    /**
     * Trả báo giá sân cho lựa chọn của khách ở danh mục công khai.
     */
    @GetMapping("/price-quote")
    public ApiResponse<?> quote(@RequestParam UUID courtId, @RequestParam UUID timeSlotId) {
        return ApiResponse.success(service.quote(courtId, timeSlotId));
    }
}
