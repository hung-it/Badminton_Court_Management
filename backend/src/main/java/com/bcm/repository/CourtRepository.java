package com.bcm.repository;

import com.bcm.entity.Court;
import com.bcm.entity.CourtStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Truy vấn danh sách sân và lấy khóa hàng khi luồng đặt sân hoặc quản trị cần sửa dữ liệu liên quan.
 */
public interface CourtRepository extends JpaRepository<Court, UUID> {
    /**
     * Lấy các sân chưa xóa của một cơ sở theo số thứ tự sân.
     */
    List<Court> findByBranchIdAndDeletedAtIsNullOrderByBranchCourtNumberAsc(UUID branchId);

    /**
     * Đối chiếu trạng thái cơ sở có liên kết với sân.
     */
    @Query(value = "select exists(select 1 from branches where id=:id and active and deleted_at is null)", nativeQuery = true)
    boolean isBranchActive(@Param("id") UUID id);

    /**
     * Lấy danh sách sân chưa xóa, sắp tăng dần theo mã sân.
     */
    List<Court> findByDeletedAtIsNullOrderByCourtCodeAsc();

    /**
     * Tìm sân theo khóa chính, loại các bản ghi đã xóa mềm.
     */
    Optional<Court> findByIdAndDeletedAtIsNull(UUID id);

    /**
     * Kiểm tra mã sân bị trùng với một bản ghi khác.
     */
    boolean existsByCourtCodeAndIdNot(Integer courtNumber, UUID id);

    // Khóa các bản ghi sân theo thứ tự cố định khi tạo lượt đặt sân.
    /**
     * Khóa các sân cần đặt theo thứ tự nhất quán để tránh xung đột khi ghi đồng thời.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Court c where c.id in :ids order by c.id")
    List<Court> findAllForBookingWithLock(@Param("ids") List<UUID> ids);

    /**
     * Truy vấn các sân cần kiểm tra khả năng đặt theo bộ lọc lịch trống.
     */
    @Query("""
            select c from Court c
            where c.status = :status and c.deletedAt is null and c.basePrice > 0
              and (c.branchId is null or exists(select 1 from Branch b where b.id = c.branchId and b.active = true and b.deletedAt is null))
              and (:courtId is null or c.id = :courtId)
            order by c.courtCode
            """)
    List<Court> findForAvailability(@Param("status") CourtStatus status,
                                    @Param("courtId") UUID courtId);
}
