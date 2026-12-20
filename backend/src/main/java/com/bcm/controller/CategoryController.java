package com.bcm.controller;

import com.bcm.dto.request.CategoryRequest;
import com.bcm.dto.response.ApiResponse;
import com.bcm.entity.Category;
import com.bcm.service.MasterDataService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * Cung cấp API quản lý danh mục sản phẩm cho các chức năng bán hàng và nhập kho.
 */
@RestController
@RequestMapping("/admin/categories")
@RequiredArgsConstructor
public class CategoryController {
    private final MasterDataService service;

    /**
     * Trả danh sách danh mục sản phẩm để frontend hiển thị và áp dụng bộ lọc nếu API nhận bộ lọc.
     */
    @GetMapping
    public ApiResponse<List<Category>> list() {
        return ApiResponse.success(service.categories());
    }

    /**
     * Tra chi tiết danh mục sản phẩm theo mã từ đường dẫn.
     */
    @GetMapping("/{id}")
    public ApiResponse<Category> get(@PathVariable UUID id) {
        return ApiResponse.success(service.category(id));
    }

    /**
     * Nhận và kiểm tra dữ liệu tạo danh mục sản phẩm, rồi chuyển cho dịch vụ lưu.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<Category> create(@Valid @RequestBody CategoryRequest r) {
        return ApiResponse.success(service.saveCategory(null, r));
    }

    /**
     * Nhận dữ liệu sửa danh mục sản phẩm theo mã và chuyển cho dịch vụ xử lý.
     */
    @PutMapping("/{id}")
    public ApiResponse<Category> update(
            @PathVariable UUID id, @Valid @RequestBody CategoryRequest r) {
        return ApiResponse.success(service.saveCategory(id, r));
    }

    /**
     * Nhận yêu cầu xóa danh mục sản phẩm theo mã và chuyển cho dịch vụ kiểm tra điều kiện.
     */
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable UUID id) {
        service.deleteCategory(id);
        return ApiResponse.success("Đã xóa");
    }
}
