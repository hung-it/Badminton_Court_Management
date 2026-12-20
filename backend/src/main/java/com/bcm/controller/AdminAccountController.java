package com.bcm.controller;

import com.bcm.dto.request.AdminAccountUpdateRequest;
import com.bcm.dto.request.AdminAccountCreateRequest;
import com.bcm.dto.response.ApiResponse;
import com.bcm.service.AdminAccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

/**
 * Nhận yêu cầu quản trị tài khoản, gồm tra cứu, tạo, cập nhật, khóa và mở khóa theo quyền của quản trị viên.
 */
@RestController
@RequestMapping("/admin/accounts")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@io.swagger.v3.oas.annotations.tags.Tag(
        name = "Account administration",
        description =
                "ADMIN only; create STAFF/CUSTOMER accounts. Existing account roles remain read-only and sourced from user_roles")
public class AdminAccountController {
    private final AdminAccountService service;

    /**
     * Nhận và kiểm tra dữ liệu tạo tài khoản, rồi chuyển cho dịch vụ lưu.
     */
    @PostMapping
    @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    @io.swagger.v3.oas.annotations.Operation(
            summary = "Thêm tài khoản Thu ngân hoặc Khách hàng",
            description =
                    "Chỉ ADMIN. role là STAFF hoặc CUSTOMER; không tạo ADMIN. User, một vai trò và hồ sơ tương ứng được tạo trong cùng transaction; email trùng trả 409. Mật khẩu được lưu BCrypt và không trả về trong phản hồi.")
    public ApiResponse<?> create(@Valid @RequestBody AdminAccountCreateRequest r) {
        return ApiResponse.success(service.create(r));
    }

    /**
     * Trả danh sách tài khoản để frontend hiển thị và áp dụng bộ lọc nếu API nhận bộ lọc.
     */
    @GetMapping
    public ApiResponse<?> list(
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "") String role,
            @RequestParam(defaultValue = "created") String sort,
            @RequestParam(defaultValue = "0") int page) {
        return ApiResponse.success(service.list(search, role, sort, page));
    }

    /**
     * Trả thông tin chi tiết của tài khoản theo mã từ đường dẫn.
     */
    @GetMapping("/{id}")
    public ApiResponse<?> detail(@PathVariable UUID id) {
        return ApiResponse.success(service.detail(id));
    }

    /**
     * Nhận dữ liệu sửa tài khoản theo mã và chuyển cho dịch vụ xử lý.
     */
    @PutMapping("/{id}")
    public ApiResponse<?> update(
            @PathVariable UUID id, @Valid @RequestBody AdminAccountUpdateRequest r) {
        service.update(id, r);
        return ApiResponse.success("Account updated");
    }

    /**
     * Nhận yêu cầu khóa hoặc vô hiệu hóa tài khoản theo mã, rồi gọi dịch vụ quản trị thực hiện.
     */
    @DeleteMapping("/{id}")
    public ApiResponse<?> disable(@PathVariable UUID id) {
        service.disable(id);
        return ApiResponse.success("Account locked");
    }

    /**
     * Nhận yêu cầu mở khóa tài khoản khách theo mã.
     */
    @PostMapping("/{id}/unlock")
    public ApiResponse<?> unlock(@PathVariable UUID id) {
        service.unlock(id);
        return ApiResponse.success("Account unlocked");
    }
}
