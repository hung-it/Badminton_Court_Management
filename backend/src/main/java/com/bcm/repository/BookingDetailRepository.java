package com.bcm.repository;

import com.bcm.entity.BookingDetail;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Đọc và ghi chi tiết sân theo lượt đặt. Truy vấn theo sân, ngày và khung giờ phục vụ kiểm tra chỗ trống.
 */
public interface BookingDetailRepository extends JpaRepository<BookingDetail, UUID> {
    /**
     * Đọc các chi tiết chưa xóa của lượt đặt để kiểm tra lịch và tính giá.
     */
    @Query("select d from BookingDetail d join fetch d.court join fetch d.timeSlot where d.booking.id in :ids")
    List<BookingDetail> findActiveDetails(@Param("ids") List<UUID> ids);

    /**
     * Lấy mã các sân đang được tham chiếu bởi lượt đặt.
     */
    @Query("select distinct d.court.id from BookingDetail d where d.booking.id = :bookingId")
    List<UUID> findCourtIdsForBooking(@Param("bookingId") UUID bookingId);

    /**
     * Xóa tập chi tiết được thay thế khi nghiệp vụ đã kiểm tra quyền và khóa tài nguyên.
     */
    @Modifying(flushAutomatically = true)
    @Query("delete from BookingDetail d where d.booking.id = :bookingId")
    int deleteForReplacement(@Param("bookingId") UUID bookingId);

    /**
     * Tìm các khung chồng với yêu cầu đổi lịch, có xét lượt đặt đang được chỉnh sửa.
     */
    @Query("""
            select d.timeSlot.id from BookingDetail d
            where d.bookingDate = :date and d.court.id = :courtId
              and d.timeSlot.id in :slotIds and d.booking.id <> :bookingId
            """)
    List<UUID> findConflictingReplacementSlots(@Param("bookingId") UUID bookingId,
            @Param("date") LocalDate date, @Param("courtId") UUID courtId,
            @Param("slotIds") List<UUID> slotIds);
    /**
     * Truy vấn dữ liệu chi tiết khung sân để trả lịch sử đặt sân.
     */
    @Query("""
            select d from BookingDetail d join fetch d.court join fetch d.timeSlot
            where d.booking.id = :bookingId
            order by d.bookingDate, d.timeSlot.startTime, d.court.branchId,
                     d.court.branchCourtNumber, d.court.courtCode, d.court.id, d.id
            """)
    List<BookingDetail> findHistoryDetails(@Param("bookingId") UUID bookingId);


    /**
     * Xóa chi tiết chiếm chỗ của một lượt đã xử lý hết hạn.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from BookingDetail d where d.booking.id = :bookingId")
    int deleteAllForExpiredBooking(@Param("bookingId") UUID bookingId);

    /**
     * Truy vấn các khung đã bị chiếm trong ngày để tính lịch trống.
     */
    @Query("""
            select d.court.id as courtId, d.timeSlot.id as timeSlotId, d.booking.status as bookingStatus
            from BookingDetail d
            where d.bookingDate = :date
              and (:courtId is null or d.court.id = :courtId)
            """)
    List<OccupiedSlot> findOccupiedSlots(@Param("date") LocalDate date,
                                         @Param("courtId") UUID courtId);

    /**
     * Projection JPA chứa những trường tối thiểu nhận diện sân, khung giờ và trạng thái chiếm chỗ.
     */
    interface OccupiedSlot {
        /**
         * Trả mã sân của bản ghi chiếm chỗ do truy vấn chọn.
         */
        UUID getCourtId();
        /**
         * Trả mã khung giờ của bản ghi chiếm chỗ do truy vấn chọn.
         */
        UUID getTimeSlotId();
        /**
         * Trả trạng thái của lượt đặt gắn với bản ghi chiếm chỗ.
         */
        com.bcm.entity.BookingStatus getBookingStatus();
    }

    /**
     * Tìm giao với dữ liệu chiếm chỗ khi kiểm tra yêu cầu đặt một hoặc nhiều sân.
     */
    @Query("""
            select d.bookingDate as bookingDate, d.court.id as courtId, d.timeSlot.id as timeSlotId,
                   d.booking.status as bookingStatus
            from BookingDetail d
            where d.bookingDate in :dates and d.court.id in :courtIds and d.timeSlot.id in :slotIds
            """)
    List<OccupiedBookingSlot> findOccupiedSlotsForBooking(@Param("dates") List<LocalDate> dates,
                                                         @Param("courtIds") List<UUID> courtIds,
                                                         @Param("slotIds") List<UUID> slotIds);

    /**
     * Mở rộng bản ghi chiếm chỗ với ngày chơi để kiểm tra nhiều ngày trong một truy vấn.
     */
    interface OccupiedBookingSlot extends OccupiedSlot {
        /**
         * Trả ngày chơi của chi tiết chiếm chỗ.
         */
        LocalDate getBookingDate();
    }
}
