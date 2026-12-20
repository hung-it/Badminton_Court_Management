package com.bcm.repository;

import com.bcm.entity.PaymentTransaction;
import com.bcm.entity.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

/**
 * Tra cứu giao dịch theo mã cổng thanh toán hoặc lượt đặt, kiểm tra khoản thu và khóa bản ghi cần đối soát.
 */
public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, UUID> {
    /**
     * Đọc các phiếu thu liên quan đến hóa đơn để hiển thị và đối soát.
     */
    @Query("select p from PaymentTransaction p where p.invoice.id=:invoiceId or (p.booking.id=:bookingId and p.invoice is null and exists (select i.id from Invoice i where i.id=:invoiceId and i.bookingId=:bookingId and i.parentInvoiceId is null)) order by case when p.booking is not null then 0 else 1 end, p.createdAt, p.id")
    List<PaymentTransaction> findInvoiceReceipts(@Param("invoiceId") UUID invoiceId, @Param("bookingId") UUID bookingId);

    /**
     * Đọc lịch sử các khoản thanh toán gắn với lượt đặt.
     */
    @Query("""
            select p from PaymentTransaction p
            where p.booking.id = :bookingId and p.invoice is null
            order by p.createdAt desc, p.id desc
            """)
    List<PaymentTransaction> findBookingHistory(@Param("bookingId") UUID bookingId);

    /**
     * Kiểm tra đã có giao dịch gắn với hóa đơn hay chưa.
     */
    boolean existsByInvoiceId(UUID invoiceId);

    /**
     * Kiểm tra lượt đặt có giao dịch ở trạng thái yêu cầu hay không.
     */
    boolean existsByBookingIdAndStatus(UUID bookingId, PaymentStatus status);
    /**
     * Kiểm tra đã có lần thanh toán hoặc khoản thu gắn với lượt đặt hay chưa.
     */
    boolean existsByBookingId(UUID bookingId);
    /**
     * Tìm giao dịch đầu tiên thỏa trạng thái, có thứ tự phụ ổn định theo mã.
     */
    Optional<PaymentTransaction> findFirstByBookingIdAndStatusOrderByCreatedAtAscIdAsc(UUID bookingId, PaymentStatus status);

    /**
     * Tìm mã lượt đặt tương ứng trước khi dịch vụ lấy khóa và kiểm tra thanh toán.
     */
    @Query("select p.booking.id from PaymentTransaction p where p.id = :id")
    Optional<UUID> findBookingIdForInitiation(@Param("id") UUID id);

    /**
     * Đọc giao dịch phục vụ đối soát thông báo từ cổng thanh toán.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PaymentTransaction p where p.id = :id")
    Optional<PaymentTransaction> findByIdForCallback(@Param("id") UUID id);
}
