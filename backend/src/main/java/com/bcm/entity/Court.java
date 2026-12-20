package com.bcm.entity;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.Setter;

/**
 * Ánh xạ một sân của cơ sở, gồm mã sân, số sân trong cơ sở, giá cơ bản, loại mặt sân và trạng thái sử dụng.
 */
@Entity
@Table(name = "courts")
@Getter
@Setter
public class Court extends BaseEntity {
    /**
     * Mã cơ sở quản lý sân này.
     */
    @Column(name = "branch_id")
    private java.util.UUID branchId;

    /**
     * Số thứ tự của sân trong cơ sở, dùng khi hiển thị tên sân cho khách.
     */
    @Column(name = "court_number")
    private Integer branchCourtNumber;

    /**
     * Mã sân toàn hệ thống dùng cho tra cứu và báo cáo.
     */
    @Column(name = "court_code", nullable = false, unique = true)
    private Integer courtCode;

    // Bản ghi cũ chưa có chi nhánh vẫn giữ cách hiển thị cũ cho đến khi được gán chi nhánh.
    /**
     * Trả số thứ tự của sân trong cơ sở qua thuộc tính dùng ở phản hồi.
     */
    public Integer getCourtNumber() {
        return branchCourtNumber != null ? branchCourtNumber : courtCode;
    }

    @Column(nullable = false, length = 255)
    private String name;

    @Column(name = "district", length = 150)
    private String district;

    @Column(length = 500)
    private String address;

    @Enumerated(EnumType.STRING)
    @Column(length = 100, nullable = false)
    private CourtType type;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private CourtStatus status;

    /**
     * Giá cơ bản để tính giá theo khung giờ trước ưu đãi.
     */
    @Column(name = "base_price", nullable = false, precision = 10, scale = 2)
    private java.math.BigDecimal basePrice;
}
