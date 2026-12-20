package com.bcm.repository;

import com.bcm.entity.Invoice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Truy vấn lịch sử hóa đơn, hóa đơn nháp, tổng doanh thu và dữ liệu cho kết toán sân.
 */
public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {
    /**
     * Tìm hóa đơn theo khóa yêu cầu POS để nhận diện trường hợp client gửi lại đơn.
     */
    java.util.Optional<Invoice> findByPosRequestKey(UUID key);
    /**
     * Đọc và khóa hóa đơn trước khi chuyển trạng thái.
     */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invoice i where i.id=:id")
    java.util.Optional<Invoice> findForUpdate(@Param("id") UUID id);


    /**
     * Tra hóa đơn lịch sử bằng ngày, từ khóa, người mua hoặc phương thức theo bộ lọc truy vấn.
     */
    @Query("select i from Invoice i where i.deletedAt is null and i.parentInvoiceId is null and (:status='' or i.status=:status) and (:customerId is null or i.customerId=:customerId) and i.createdAt>=:from and i.createdAt<:to and (:method='' or (i.status='PAID' and exists (select p.id from PaymentTransaction p where p.status=com.bcm.entity.PaymentStatus.SUCCESS and cast(p.paymentMethod as string)=:method and (p.invoice.id=i.id or (p.booking.id=i.bookingId and i.parentInvoiceId is null)))) or (i.status<>'PAID' and cast(i.paymentMethod as string)=:method)) and (:search='%%' or exists (select c.id from Customer c where c.id=i.customerId and (lower(c.fullName) like :search or c.phone like :search)) or i.buyerPhone like :search or lower(cast(i.id as string)) like :search or lower(cast(i.bookingId as string)) like :search)")
    org.springframework.data.domain.Page<Invoice> searchPaidHistory(@Param("from") LocalDateTime from,@Param("to") LocalDateTime to,@Param("search") String search,@Param("method") String method,@Param("customerId") UUID customerId,@Param("status") String status,org.springframework.data.domain.Pageable pageable);


	/**
	 * Cộng tiền hàng của các hóa đơn cùng lượt đặt theo trạng thái yêu cầu.
	 */
	@Query("select coalesce(sum(i.productFee), 0) from Invoice i "
	    + "where i.bookingId = :bookingId and i.status = :status")
	BigDecimal sumProductFeeByBookingIdAndStatus(
	    @Param("bookingId") UUID bookingId,
	    @Param("status") String status);

	/**
	 * Cộng giảm giá đã ghi trên các hóa đơn của lượt đặt theo trạng thái yêu cầu.
	 */
	@Query("select coalesce(sum(i.discountAmount), 0) from Invoice i "
	    + "where i.bookingId = :bookingId and i.status = :status")
	BigDecimal sumDiscountAmountByBookingIdAndStatus(
	    @Param("bookingId") UUID bookingId,
	    @Param("status") String status);

    /**
     * Tra các hóa đơn thuộc lượt đặt và có trạng thái được chỉ định.
     */
    java.util.List<Invoice> findByBookingIdAndStatus(UUID bookingId, String status);

    /**
     * Tra và khóa hóa đơn liên quan cần đối soát trong khi trả sân.
     */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invoice i where i.bookingId=:bookingId and i.status=:status and i.deletedAt is null order by i.id")
    java.util.List<Invoice> findByBookingIdAndStatusForUpdate(@Param("bookingId") UUID bookingId, @Param("status") String status);


	    /**
	     * Projection JPA nhận các số tiền tổng hợp do truy vấn doanh thu trả về.
	     */
	    interface RevenueTotals {
            /**
             * Đọc tổng phần tiền sân từ kết quả truy vấn cộng doanh thu.
             */
            BigDecimal getCourtFee();
            /**
             * Đọc tổng phần tiền hàng từ kết quả truy vấn cộng doanh thu.
             */
            BigDecimal getProductFee();
            /**
             * Đọc tổng giá trị hóa đơn trong tập kết quả.
             */
            BigDecimal getTotalAmount();
            /**
             * Đọc tổng giảm giá của tập hóa đơn được truy vấn.
             */
            BigDecimal getDiscountAmount();
        }

	    /**
	     * Tổng hợp các thành phần doanh thu từ hóa đơn có trạng thái và kỳ ghi nhận phù hợp.
	     */
	    @Query("select coalesce(sum(i.courtFee), 0) as courtFee, coalesce(sum(i.productFee), 0) as productFee, coalesce(sum(i.totalAmount), 0) as totalAmount, coalesce(sum(i.discountAmount), 0) as discountAmount "
		    + "from Invoice i where i.status = :status and i.deletedAt is null "
		    + "and i.createdAt >= :from and i.createdAt < :to")
	    RevenueTotals sumRevenueByPeriod(
		    @Param("status") String status,
		    @Param("from") LocalDateTime from,
		    @Param("to") LocalDateTime to);
}
