package com.bcm.controller;

import com.bcm.dto.request.CourtPromotionRequest;
import com.bcm.dto.response.ApiResponse;
import com.bcm.service.CourtPromotionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.*;

/**
 * Cung cấp API quản lý chương trình khuyến mãi tiền sân và báo giá sân sau khuyến mãi.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/court-promotions")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Court promotion management")
public class CourtPromotionController {
    private final CourtPromotionService service;

    /**
     * Trả danh sách quy tắc ưu đãi tiền sân để frontend hiển thị và áp dụng bộ lọc nếu API nhận bộ lọc.
     */
    @GetMapping
    public ApiResponse<?> list() {
        return ApiResponse.success(service.list());
    }

    /**
     * Nhận và kiểm tra dữ liệu tạo quy tắc ưu đãi tiền sân, rồi chuyển cho dịch vụ lưu.
     */
    @PostMapping
    public ApiResponse<?> create(@Valid @RequestBody CourtPromotionRequest v) {
        service.save(null, v);
        return ApiResponse.success("Đã lưu", null);
    }

    /**
     * Nhận dữ liệu sửa quy tắc ưu đãi tiền sân theo mã và chuyển cho dịch vụ xử lý.
     */
    @PutMapping("/{id}")
    public ApiResponse<?> update(
            @PathVariable UUID id, @Valid @RequestBody CourtPromotionRequest v) {
        service.save(id, v);
        return ApiResponse.success("Đã lưu", null);
    }

    /**
     * Nhận yêu cầu xóa quy tắc ưu đãi tiền sân theo mã được chọn.
     */
    @DeleteMapping("/{id}")
    public ApiResponse<?> remove(@PathVariable UUID id) {
        service.remove(id);
        return ApiResponse.success("Đã xóa", null);
    }

    /**
     * Dữ liệu yêu cầu bật hoặc tắt chương trình hay quy tắc khuyến mãi tiền sân.
     */
    public record State(boolean active) {}

    /**
     * Trả chương trình ưu đãi tiền sân cùng các quy tắc tương ứng.
     */
    @GetMapping("/programs")
    public ApiResponse<?> programs() {
        return ApiResponse.success(service.programs(false));
    }

    /**
     * Tiếp nhận cấu hình để tạo một chương trình ưu đãi tiền sân.
     */
    @PostMapping("/programs")
    public ApiResponse<?> createProgram(@Valid @RequestBody CourtPromotionRequest.Program v) {
        return ApiResponse.success(service.saveProgram(null, v));
    }

    /**
     * Tiếp nhận thông tin cập nhật chương trình và quy tắc của nó.
     */
    @PutMapping("/programs/{id}")
    public ApiResponse<?> updateProgram(
            @PathVariable UUID id, @Valid @RequestBody CourtPromotionRequest.Program v) {
        return ApiResponse.success(service.saveProgram(id, v));
    }

    /**
     * Nhận thao tác bật hoặc tắt chương trình ưu đãi.
     */
    @PatchMapping("/programs/{id}/status")
    public ApiResponse<?> programState(@PathVariable UUID id, @RequestBody State v) {
        service.programState(id, v.active(), false);
        return ApiResponse.success("Đã cập nhật", null);
    }

    /**
     * Nhận yêu cầu xóa chương trình ưu đãi theo mã.
     */
    @DeleteMapping("/programs/{id}")
    public ApiResponse<?> deleteProgram(@PathVariable UUID id) {
        service.programState(id, false, true);
        return ApiResponse.success("Đã ngừng chương trình", null);
    }

    /**
     * Nhận thao tác bật hoặc tắt một quy tắc của chương trình.
     */
    @PatchMapping("/programs/{id}/rules/{rule}/status")
    public ApiResponse<?> ruleState(
            @PathVariable UUID id, @PathVariable UUID rule, @RequestBody State v) {
        service.ruleState(id, rule, v.active(), false);
        return ApiResponse.success("Đã cập nhật", null);
    }

    /**
     * Nhận yêu cầu xóa một quy tắc ưu đãi theo mã.
     */
    @DeleteMapping("/programs/{id}/rules/{rule}")
    public ApiResponse<?> deleteRule(@PathVariable UUID id, @PathVariable UUID rule) {
        service.ruleState(id, rule, false, true);
        return ApiResponse.success("Đã ngừng quy tắc", null);
    }
}
