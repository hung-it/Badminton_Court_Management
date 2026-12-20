package com.bcm.repository;

import com.bcm.entity.Supplier;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Truy vấn nhà cung cấp để quản trị danh mục và kiểm tra dữ liệu phiếu nhập.
 */
@Repository
public interface SupplierRepository extends JpaRepository<Supplier, UUID> {

    /**
     * Lấy danh sách nhà cung cấp chưa xóa, sắp tăng dần theo tên.
     */
    List<Supplier> findAllByDeletedAtIsNullOrderByNameAsc();
}