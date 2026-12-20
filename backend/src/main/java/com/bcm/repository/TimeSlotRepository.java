package com.bcm.repository;

import com.bcm.entity.TimeSlot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Truy vấn khung giờ hoặc khóa bản ghi khi đặt sân và khi quản trị sửa danh mục.
 */
public interface TimeSlotRepository extends JpaRepository<TimeSlot, UUID> {

    // Luồng đặt sân khóa Court trước. Khóa chia sẻ trên khung giờ cho phép đặt các sân khác nhau đồng thời.
    /**
     * Khóa các khung giờ được chọn khi tạo hoặc sửa lượt đặt.
     */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_READ)
    @Query("select t from TimeSlot t where t.id in :ids and t.deletedAt is null order by t.id")
    List<TimeSlot> findForBookingWithLock(@Param("ids") Iterable<UUID> ids);

    /**
     * Khóa một khung giờ trước thao tác quản trị cần cập nhật.
     */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TimeSlot t where t.id=:id and t.deletedAt is null")
    Optional<TimeSlot> findForUpdate(@Param("id") UUID id);

    /**
     * Lấy danh sách khung giờ chưa xóa, sắp tăng dần theo giờ bắt đầu.
     */
    List<TimeSlot> findByDeletedAtIsNullOrderByStartTimeAsc();

    /**
     * Tìm khung giờ theo khóa chính, loại các bản ghi đã xóa mềm.
     */
    Optional<TimeSlot> findByIdAndDeletedAtIsNull(UUID id);

    /**
     * Đọc các khung giờ chưa xóa từ danh sách mã đã chọn.
     */
    List<TimeSlot> findByIdInAndDeletedAtIsNull(Iterable<UUID> ids);

    /**
     * Lấy khung giờ đang sử dụng theo thứ tự bắt đầu, kết thúc và mã.
     */
    List<TimeSlot> findByDeletedAtIsNullOrderByStartTimeAscEndTimeAscIdAsc();

    /**
     * Kiểm tra khoảng giờ mới có chồng với khung giờ đã có hay không.
     */
    @Query(
            "select count(t)>0 from TimeSlot t where t.deletedAt is null and t.id <> :id and"
                + " t.startTime < :end and t.endTime > :start")
    boolean overlaps(
            @Param("id") UUID id,
            @Param("start") java.time.LocalTime start,
            @Param("end") java.time.LocalTime end);
}
