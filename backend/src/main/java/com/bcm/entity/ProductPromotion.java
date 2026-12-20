package com.bcm.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

/**
 * Ánh xạ chương trình khuyến mãi sản phẩm, phạm vi hiệu lực và thông tin quản trị chương trình.
 */
@Entity
@Table(name = "promotions")
@Getter
@Setter
public class ProductPromotion extends BaseEntity {
    @Column(nullable = false, unique = true, length = 50)
    private String code;
    @Column(nullable = false, length = 255)
    private String name;
    @Column(length=2000)
    private String description;
    @Column(name = "valid_from", nullable = false)
    private LocalDate validFrom;
    @Column(name = "valid_to", nullable = false)
    private LocalDate validTo;
    @Column(name = "is_active", nullable = false)
    private boolean active;
}
