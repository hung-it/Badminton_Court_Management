package com.bcm.repository;

import com.bcm.entity.Booking;
import com.bcm.entity.BookingStatus;
import com.bcm.dto.response.BookingSummaryResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Đọc, lưu và khóa lượt đặt. Tìm lượt hết hạn, lượt cần kết toán và lịch sử của khách.
 */
public interface BookingRepository extends JpaRepository<Booking, UUID> {
    /**
     * Chọn các lượt có thể được bộ lập lịch xử lý kết toán tự động.
     */
    @Query(value="""
        select b.id from bookings b
        join booking_details d on d.booking_id=b.id join time_slots t on t.id=d.time_slot_id
        where b.status='PAID'
          and not exists(select 1 from invoices i where i.booking_id=b.id and i.status in ('DRAFT','PAID'))
          and (b.final_amount=0 or (
            (select count(*) from payment_transactions p where p.booking_id=b.id and p.status='SUCCESS')=1
            and exists(select 1 from payment_transactions p where p.booking_id=b.id and p.status='SUCCESS'
              and p.amount=b.final_amount and p.transaction_id is not null and p.transaction_date is not null
              and ((p.source='GATEWAY' and p.payment_method='VNPAY') or (p.source='MANUAL' and p.confirmed_by_user is not null)))))
        group by b.id having max(d.booking_date + t.end_time)<=:cutoff
        order by max(d.booking_date + t.end_time),b.id limit 100
        """,nativeQuery=true)
    List<UUID> findAutoCheckoutCandidates(@Param("cutoff") LocalDateTime cutoff);
    /**
     * Đọc lịch sử lượt đặt theo mã hồ sơ khách và thông tin phân trang.
     */
    @Query(value = """
            select new com.bcm.dto.response.BookingSummaryResponse(
                b.id, b.customer.id, b.status, b.courtFee, b.expiresAt, b.createdAt, b.updatedAt,
                b.discountAmount, (b.courtFee - b.discountAmount))
            from Booking b where b.customer.id = :customerId
              and (:status is null or b.status = :status)
            order by b.createdAt desc, b.id desc
            """, countQuery = """
            select count(b) from Booking b where b.customer.id = :customerId
              and (:status is null or b.status = :status)
            """)
    Page<BookingSummaryResponse> findHistory(@Param("customerId") UUID customerId,
                                           @Param("status") BookingStatus status, Pageable pageable);

    /**
     * Tìm lượt giữ chỗ đã đến mốc cần kiểm tra hết hạn theo một lô.
     */
    @Query("""
            select b.id from Booking b
            where b.status = :status and ((b.expiresAt is not null and b.expiresAt <= :now)
              or (b.checkoutReleaseAt is not null and b.checkoutReleaseAt <= :now))
            order by b.expiresAt, b.id
            """)
    List<UUID> findExpirationCandidates(@Param("status") BookingStatus status, @Param("now") LocalDateTime now);

    /**
     * Lấy lượt đặt bằng khóa hàng để kiểm tra hết hạn hoặc xử lý đồng thời.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b where b.id = :id")
    Optional<Booking> findByIdForExpiration(@Param("id") UUID id);

    // Khi hết hạn, giữ nguyên các mốc thời gian kiểm toán và các trường còn lại của bản ghi đặt sân.
    /**
     * Cập nhật trạng thái hết hạn theo điều kiện và trả kết quả cập nhật cho dịch vụ.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Booking b set b.status = :status where b.id = :id")
    int updateExpirationStatus(@Param("id") UUID id, @Param("status") BookingStatus status);

    /**
     * Tìm mã lượt đặt phù hợp với tiền tố mà nhân viên nhập.
     */
    @Query(value = "select id from bookings where cast(id as text) like lower(concat(:prefix, '%')) limit 2", nativeQuery = true)
    List<UUID> findIdsByPrefix(@Param("prefix") String prefix);

    /**
     * Lấy lượt đặt theo nhóm trạng thái, đưa các lượt tạo gần đây lên trước.
     */
    @Query("select b from Booking b where b.status in :statuses order by b.createdAt desc")
    List<Booking> findByStatusInOrderByCreatedAtDesc(@Param("statuses") List<BookingStatus> statuses);
}
