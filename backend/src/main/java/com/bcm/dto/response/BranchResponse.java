package com.bcm.dto.response;

import java.util.UUID;

/**
 * Thông tin cơ sở sân đã chuẩn hóa để frontend hiển thị.
 */
public record BranchResponse(
        UUID id,
        String code,
        String name,
        String district,
        String address,
        boolean active,
        String status,
        long courtCount
) {
    /**
     * Khởi tạo phản hồi từ các giá trị thành phần, dùng giá trị mặc định cho trường không nhận qua overload này.
     */
    public BranchResponse(UUID id, String code, String name, String district, String address, boolean active, long courtCount) {
        this(id, code, name, district, address, active, active ? "AVAILABLE" : "CLOSED", courtCount);
    }

    /**
     * Khởi tạo phản hồi từ các giá trị thành phần, dùng giá trị mặc định cho trường không nhận qua overload này.
     */
    public BranchResponse(UUID id, String code, String name, String district, String address, long courtCount) {
        this(id, code, name, district, address, true, "AVAILABLE", courtCount);
    }
}
