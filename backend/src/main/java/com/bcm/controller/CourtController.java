package com.bcm.controller;

import com.bcm.dto.request.CourtRequest;
import com.bcm.dto.request.CourtBatchRequest;
import com.bcm.dto.response.ApiResponse;
import com.bcm.entity.Court;
import com.bcm.service.MasterDataService;
import com.bcm.service.CourtBatchService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * Cung cấp API tra cứu, thêm từng sân hoặc nhiều sân, cập nhật và xóa mềm sân.
 */
@RestController
@RequestMapping("/admin/courts")
@RequiredArgsConstructor
public class CourtController {
    private final MasterDataService service;
    private final CourtBatchService batchService;

    /**
     * Nhận thông tin cơ sở và số lượng sân cần tạo trong cùng một thao tác.
     */
    @PostMapping("/batch")
    @ResponseStatus(HttpStatus.CREATED)
    @io.swagger.v3.oas.annotations.Operation(summary = "Tạo nhiều sân theo số lượng, có thể tạo kèm chi nhánh mới; toàn bộ thao tác cùng một transaction")
    public ApiResponse<List<Court>> createBatch(@Valid @RequestBody CourtBatchRequest r) {
        return ApiResponse.success(batchService.create(r));
    }

    /**
     * Trả danh sách sân để frontend hiển thị và áp dụng bộ lọc nếu API nhận bộ lọc.
     */
    @GetMapping
    public ApiResponse<List<Court>> list() {
        return ApiResponse.success(service.courts());
    }

    /**
     * Tra chi tiết sân theo mã từ đường dẫn.
     */
    @GetMapping("/{id}")
    public ApiResponse<Court> get(@PathVariable UUID id) {
        return ApiResponse.success(service.court(id));
    }

    /**
     * Nhận và kiểm tra dữ liệu tạo sân, rồi chuyển cho dịch vụ lưu.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<Court> create(@Valid @RequestBody CourtRequest r) {
        return ApiResponse.success(service.saveCourt(null, r));
    }

    /**
     * Nhận dữ liệu sửa sân theo mã và chuyển cho dịch vụ xử lý.
     */
    @PutMapping("/{id}")
    public ApiResponse<Court> update(@PathVariable UUID id, @Valid @RequestBody CourtRequest r) {
        return ApiResponse.success(service.saveCourt(id, r));
    }

    /**
     * Nhận yêu cầu xóa sân theo mã và chuyển cho dịch vụ kiểm tra điều kiện.
     */
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable UUID id) {
        service.deleteCourt(id);
        return ApiResponse.success("Đã xóa");
    }
}
