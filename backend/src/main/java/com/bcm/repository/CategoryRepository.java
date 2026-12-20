package com.bcm.repository;

import com.bcm.entity.Category;

import org.springframework.data.jpa.repository.*;

import java.util.*;

/**
 * Truy vấn và khóa danh mục khi thay đổi danh mục hoặc sản phẩm liên quan.
 */
public interface CategoryRepository extends JpaRepository<Category, UUID> {
    /**
     * Đọc và khóa danh mục để đồng bộ với các thao tác đang sửa sản phẩm liên quan.
     */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Category c where c.id=:id")
    Optional<Category> findForUpdate(@org.springframework.data.repository.query.Param("id") UUID id);
    /**
     * Lấy danh sách danh mục chưa xóa, sắp tăng dần theo tên danh mục.
     */
    List<Category> findByDeletedAtIsNullOrderByCategoryNameAsc();

    /**
     * Tìm danh mục theo khóa chính, loại các bản ghi đã xóa mềm.
     */
    Optional<Category> findByIdAndDeletedAtIsNull(UUID id);

    /**
     * Kiểm tra trùng tên danh mục đang dùng, bỏ qua chữ hoa thường và mã danh mục đang sửa.
     */
    boolean existsByCategoryNameIgnoreCaseAndDeletedAtIsNullAndIdNot(String categoryName, UUID id);
}
