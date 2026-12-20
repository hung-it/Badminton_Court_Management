package com.bcm.controller;

import com.bcm.dto.request.ProductRequest;
import com.bcm.dto.response.ApiResponse;
import com.bcm.entity.Product;
import com.bcm.service.MasterDataService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * Cung cấp API quản lý sản phẩm và duyệt thay đổi giá bán.
 */
@RestController
@RequestMapping("/admin/products")
@RequiredArgsConstructor
public class ProductController {
    private final MasterDataService service;
    private final com.bcm.service.ProductPriceService prices;

    /**
     * Nhận mức giá cần duyệt để dịch vụ cập nhật giá bán hiệu lực.
     */
    @PostMapping("/{id}/approve-price")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    @io.swagger.v3.oas.annotations.Operation(summary="Duyệt giá niêm yết hàng nhập kho",description="Giá 0 là chờ duyệt, bị ẩn/chặn ở POS. Chỉ Admin duyệt giá >0; kiểm tra version và khóa sản phẩm để tránh ghi đè thay đổi tồn kho/giá. Không thêm trạng thái vào schema.")
    public ApiResponse<Product> approvePrice(@PathVariable UUID id,@Valid @RequestBody com.bcm.dto.request.ApproveProductPriceRequest request){
        return ApiResponse.success(prices.approve(id,request.price(),request.version()));
    }

    /**
     * Trả danh sách sản phẩm để frontend hiển thị và áp dụng bộ lọc nếu API nhận bộ lọc.
     */
    @GetMapping
    public ApiResponse<List<Product>> list() {
        return ApiResponse.success(service.products());
    }

    /**
     * Tra chi tiết sản phẩm theo mã từ đường dẫn.
     */
    @GetMapping("/{id}")
    public ApiResponse<Product> get(@PathVariable UUID id) {
        return ApiResponse.success(service.product(id));
    }

    /**
     * Nhận và kiểm tra dữ liệu tạo sản phẩm, rồi chuyển cho dịch vụ lưu.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<Product> create(@Valid @RequestBody ProductRequest r) {
        return ApiResponse.success(service.saveProduct(null, r));
    }

    /**
     * Nhận dữ liệu sửa sản phẩm theo mã và chuyển cho dịch vụ xử lý.
     */
    @PutMapping("/{id}")
    public ApiResponse<Product> update(
            @PathVariable UUID id, @Valid @RequestBody ProductRequest r) {
        return ApiResponse.success(service.saveProduct(id, r));
    }

    /**
     * Nhận yêu cầu xóa sản phẩm theo mã và chuyển cho dịch vụ kiểm tra điều kiện.
     */
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable UUID id) {
        service.deleteProduct(id);
        return ApiResponse.success("Đã xóa");
    }
}
