package com.bcm.repository;

import com.bcm.entity.Branch;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

/**
 * Truy vấn cơ sở và khóa cơ sở khi thay đổi dữ liệu quản trị có thể ảnh hưởng đến các sân.
 */
public interface BranchRepository extends JpaRepository<Branch, UUID> {
    /**
     * Lấy cơ sở đang mở và chưa xóa, sắp theo mã cơ sở.
     */
    List<Branch> findByActiveTrueAndDeletedAtIsNullOrderByCodeAsc();
    /**
     * Lấy tất cả cơ sở chưa xóa, sắp theo mã cơ sở.
     */
    List<Branch> findByDeletedAtIsNullOrderByCodeAsc();
    /**
     * Kiểm tra cơ sở tương ứng có đang hoạt động và chưa bị xóa hay không.
     */
    boolean existsByIdAndActiveTrueAndDeletedAtIsNull(UUID id);
    /**
     * Tìm cơ sở theo khóa chính, loại các bản ghi đã xóa mềm.
     */
    java.util.Optional<Branch> findByIdAndDeletedAtIsNull(UUID id);
}
