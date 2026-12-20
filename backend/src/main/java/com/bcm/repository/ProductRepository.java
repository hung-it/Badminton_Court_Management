package com.bcm.repository;

import com.bcm.entity.Product;
import org.springframework.data.jpa.repository.*;

import java.util.*;

/**
 * Truy vấn sản phẩm và khóa hàng để đồng bộ cập nhật giá, tồn kho và thao tác bán hàng.
 */
public interface ProductRepository extends JpaRepository<Product, UUID> {
    /**
     * Truy vấn và khóa sản phẩm trong lúc duyệt giá.
     */
    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id=:id")
    Optional<Product> findByIdForPriceApproval(@org.springframework.data.repository.query.Param("id") UUID id);
    /**
     * Lấy danh sách sản phẩm chưa xóa, sắp tăng dần theo tên.
     */
    List<Product> findByDeletedAtIsNullOrderByNameAsc();

    /**
     * Tìm sản phẩm theo khóa chính, loại các bản ghi đã xóa mềm.
     */
    Optional<Product> findByIdAndDeletedAtIsNull(UUID id);

    /**
     * Kiểm tra danh mục còn được sản phẩm hoạt động sử dụng hay không.
     */
    boolean existsByCategoryIdAndDeletedAtIsNull(UUID categoryId);

    /**
     * Lấy danh sách sản phẩm chưa xóa, sắp tăng dần theo tên.
     */
    default List<Product> findAllByDeletedAtIsNullOrderByNameAsc() {
        return findByDeletedAtIsNullOrderByNameAsc();
    }
}
