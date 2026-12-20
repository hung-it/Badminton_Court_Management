package com.bcm.controller;

import com.bcm.dto.request.AdminCustomerRequest;
import com.bcm.dto.response.ApiResponse;
import com.bcm.service.AdminCustomerService;
import lombok.RequiredArgsConstructor;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.*;

/**
 * Cung cấp API quản trị hồ sơ khách hàng và tra cứu thông tin khách đã phát sinh giao dịch.
 */
@RestController
@RequestMapping("/admin/customers")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminCustomerController {
    private final AdminCustomerService service;

    /**
     * Trả danh sách hồ sơ khách hàng để frontend hiển thị và áp dụng bộ lọc nếu API nhận bộ lọc.
     */
    @GetMapping
    public ApiResponse<?> list(
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "created") String sort) {
        return ApiResponse.success(service.list(search, page, sort));
    }

    /**
     * Trả thông tin chi tiết của hồ sơ khách hàng theo mã từ đường dẫn.
     */
    @GetMapping("/{id}")
    public ApiResponse<?> detail(@PathVariable UUID id) {
        return ApiResponse.success(service.detail(id));
    }

    /**
     * Nhận và kiểm tra dữ liệu tạo hồ sơ khách hàng, rồi chuyển cho dịch vụ lưu.
     */
    @PostMapping
    public ApiResponse<?> create(@Valid @RequestBody AdminCustomerRequest r) {
        return ApiResponse.success(service.save(null, r));
    }

    /**
     * Nhận dữ liệu sửa hồ sơ khách hàng theo mã và chuyển cho dịch vụ xử lý.
     */
    @PutMapping("/{id}")
    public ApiResponse<?> update(
            @PathVariable UUID id, @Valid @RequestBody AdminCustomerRequest r) {
        return ApiResponse.success(service.save(id, r));
    }

    /**
     * Nhận yêu cầu xóa mềm hồ sơ khách theo mã và chuyển cho dịch vụ quản trị khách.
     */
    @DeleteMapping("/{id}")
    public ApiResponse<?> disable(@PathVariable UUID id) {
        service.disable(id);
        return ApiResponse.success("Customer disabled");
    }
}
