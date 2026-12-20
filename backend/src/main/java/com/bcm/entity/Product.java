package com.bcm.entity;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.Setter;

/**
 * Ánh xạ danh mục hàng hóa và dịch vụ, gồm loại, giá bán và số lượng tồn khi quản lý kho.
 */
@Entity
@Table(name = "products")
@Getter
@Setter
public class Product extends BaseEntity {
    /**
     * Cho biết sản phẩm sử dụng luồng quản trị duyệt giá trước khi bán.
     */
    @Transient
    private boolean priceApprovalManaged;
    @Column(name = "category_id", nullable = false)
    private java.util.UUID categoryId;

    @Column(nullable = false, length = 255)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ProductType type;

    /**
     * Mức giá bán được lưu cho sản phẩm.
     */
    @Column(nullable = false, precision = 10, scale = 2)
    private java.math.BigDecimal price;

    @Column(nullable = false, length = 50)
    private String unit;

    /**
     * Số lượng tồn do nhập kho và bán hàng cập nhật đối với hàng hóa.
     */
    @Column(name = "stock_quantity", nullable = false)
    private Integer stockQuantity;

    /**
     * Mốc phiên bản JPA dùng để phát hiện cập nhật đồng thời vào sản phẩm.
     */
    @Version
    @Column(nullable = false)
    private Integer version;

    @Column(name = "image_url", length = 2048)
    private String imageUrl;
}
