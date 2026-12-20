package com.bcm.controller;

import com.bcm.dto.request.TimeSlotRequest;
import com.bcm.dto.response.ApiResponse;
import com.bcm.entity.TimeSlot;
import com.bcm.service.MasterDataService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * Cung cấp API quản lý khung giờ, gồm thời gian bắt đầu, kết thúc và hệ số giá.
 */
@RestController
@RequestMapping("/admin/time-slots")
@RequiredArgsConstructor
public class TimeSlotController {
    private final MasterDataService service;

    /**
     * Trả danh sách khung giờ để frontend hiển thị và áp dụng bộ lọc nếu API nhận bộ lọc.
     */
    @GetMapping
    public ApiResponse<List<TimeSlot>> list() {
        return ApiResponse.success(service.slots());
    }

    /**
     * Tra chi tiết khung giờ theo mã từ đường dẫn.
     */
    @GetMapping("/{id}")
    public ApiResponse<TimeSlot> get(@PathVariable UUID id) {
        return ApiResponse.success(service.slot(id));
    }

    /**
     * Nhận và kiểm tra dữ liệu tạo khung giờ, rồi chuyển cho dịch vụ lưu.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<TimeSlot> create(@Valid @RequestBody TimeSlotRequest r) {
        return ApiResponse.success(service.saveSlot(null, r));
    }

    /**
     * Nhận dữ liệu sửa khung giờ theo mã và chuyển cho dịch vụ xử lý.
     */
    @PutMapping("/{id}")
    public ApiResponse<TimeSlot> update(
            @PathVariable UUID id, @Valid @RequestBody TimeSlotRequest r) {
        return ApiResponse.success(service.saveSlot(id, r));
    }

    /**
     * Nhận yêu cầu xóa khung giờ theo mã và chuyển cho dịch vụ kiểm tra điều kiện.
     */
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable UUID id) {
        service.deleteSlot(id);
        return ApiResponse.success("Đã xóa");
    }
}
