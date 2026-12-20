package com.bcm.controller;

import com.bcm.dto.request.ProductPromotionRequest;
import com.bcm.dto.response.*;
import com.bcm.service.ProductPromotionService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * Cung cấp API quản lý khuyến mãi sản phẩm, đơn hàng và mã voucher tại quầy.
 */
@RestController
@RequestMapping("/admin/product-promotions")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class ProductPromotionController {
    private final ProductPromotionService service;

    /**
     * Trả danh sách chương trình khuyến mãi sản phẩm để frontend hiển thị và áp dụng bộ lọc nếu API nhận bộ lọc.
     */
    @GetMapping
    public ApiResponse<List<ProductPromotionResponse>> list() {
        return ApiResponse.success(service.list());
    }

    /**
     * Nhận và kiểm tra dữ liệu tạo chương trình khuyến mãi sản phẩm, rồi chuyển cho dịch vụ lưu.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ProductPromotionResponse> create(
            @Valid @RequestBody ProductPromotionRequest request) {
        return ApiResponse.success(service.save(null, request));
    }

    /**
     * Nhận dữ liệu sửa chương trình khuyến mãi sản phẩm theo mã và chuyển cho dịch vụ xử lý.
     */
    @PutMapping("/{id}")
    public ApiResponse<ProductPromotionResponse> update(
            @PathVariable UUID id, @Valid @RequestBody ProductPromotionRequest request) {
        return ApiResponse.success(service.save(id, request));
    }

    /**
     * Nhận yêu cầu xóa chương trình khuyến mãi sản phẩm theo mã được chọn.
     */
    @DeleteMapping("/{id}")
    public ApiResponse<Void> remove(@PathVariable UUID id) {
        service.remove(id);
        return ApiResponse.success("Đã ngừng và xóa khuyến mãi");
    }
}
