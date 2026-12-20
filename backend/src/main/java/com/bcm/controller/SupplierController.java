package com.bcm.controller;

import com.bcm.dto.request.SupplierRequest;
import com.bcm.dto.response.ApiResponse;
import com.bcm.entity.Supplier;
import com.bcm.service.SupplierService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;
import java.util.UUID;

/**
 * Cung cấp API tra cứu, tạo, sửa và xóa mềm nhà cung cấp dùng trong phiếu nhập.
 */
@RestController
@RequestMapping("/suppliers")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class SupplierController {

    private final SupplierService supplierService;

    /**
     * Trả danh sách nhà cung cấp cho giao diện quản trị.
     */
    @GetMapping
    public ResponseEntity<ApiResponse<List<Supplier>>> findAll() {
        return ResponseEntity.ok(ApiResponse.success(supplierService.findAll()));
    }

    /**
     * Đọc thông tin nhà cung cấp theo mã và trả cho giao diện.
     */
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<Supplier>> findById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(supplierService.findById(id)));
    }

    /**
     * Nhận và kiểm tra dữ liệu tạo nhà cung cấp, rồi chuyển cho dịch vụ lưu.
     */
    @PostMapping
    public ResponseEntity<ApiResponse<Supplier>> create(@Valid @RequestBody SupplierRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Tạo nhà cung cấp thành công", supplierService.create(request)));
    }

    /**
     * Nhận dữ liệu sửa nhà cung cấp theo mã và chuyển cho dịch vụ xử lý.
     */
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<Supplier>> update(
            @PathVariable UUID id,
            @Valid @RequestBody SupplierRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Cập nhật nhà cung cấp thành công",
                supplierService.update(id, request)));
    }

    /**
     * Nhận yêu cầu xóa nhà cung cấp theo mã và chuyển cho dịch vụ kiểm tra điều kiện.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        supplierService.delete(id);
        return ResponseEntity.ok(ApiResponse.success("Xóa nhà cung cấp thành công"));
    }
}