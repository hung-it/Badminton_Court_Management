package com.bcm.repository;

import com.bcm.entity.ProductPromotion;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Lưu các chương trình khuyến mãi sản phẩm và tìm chương trình theo mã hoặc trạng thái.
 */
public interface ProductPromotionRepository extends JpaRepository<ProductPromotion, UUID> {
    /**
     * Kiểm tra trùng mã chương trình không phân biệt chữ hoa và chữ thường.
     */
    boolean existsByCodeIgnoreCase(String code);
}
