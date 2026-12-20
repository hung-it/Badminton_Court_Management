package com.bcm.repository;

import com.bcm.entity.ProductPromotionRule;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

/**
 * Lưu quy tắc của chương trình khuyến mãi và truy vấn điều kiện có thể áp dụng khi báo giá.
 */
public interface ProductPromotionRuleRepository extends JpaRepository<ProductPromotionRule, UUID> {
    /**
     * Tra quy tắc theo mã phục vụ áp dụng ưu đãi tại quầy.
     */
    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ProductPromotionRule r join fetch r.promotion p where upper(p.code)=:code and r.active=true and r.deletedAt is null and r.ruleType='PRODUCT'")
    Optional<ProductPromotionRule> findByCodeForPos(@Param("code") String code);
    /**
     * Truy vấn dữ liệu để hiển thị danh mục quy tắc khuyến mãi.
     */
    @Query("select r from ProductPromotionRule r join fetch r.promotion p "
            + "where r.deletedAt is null and r.ruleType='PRODUCT' and r.discountType='PERCENT' and p.deletedAt is null "
            + "order by p.createdAt desc, r.id")
    List<ProductPromotionRule> catalog();

    /**
     * Tra các quy tắc được quản lý cho chức năng quản trị.
     */
    @Query("select r from ProductPromotionRule r join fetch r.promotion p "
            + "where r.id=:id and r.deletedAt is null and r.ruleType='PRODUCT' and r.discountType='PERCENT' and p.deletedAt is null")
    Optional<ProductPromotionRule> findManaged(@Param("id") UUID id);

    /**
     * Tìm những quy tắc có dữ liệu phù hợp với truy vấn xét điều kiện áp dụng.
     */
    @Query("select r from ProductPromotionRule r join fetch r.promotion p "
            + "where r.deletedAt is null and r.ruleType='PRODUCT' and r.discountType='PERCENT' and p.deletedAt is null "
            + "and r.active=true and p.active=true and p.validFrom<=:today and p.validTo>=:today "
            + "order by p.createdAt, r.id")
    List<ProductPromotionRule> applicable(@Param("today") LocalDate today);
}
