package com.bcm.service;

import com.bcm.entity.BookingStatus;
import com.bcm.repository.BookingDetailRepository;
import com.bcm.repository.BookingRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Tìm lượt giữ chỗ cần xử lý, lấy khóa, kiểm tra lại thời hạn và xử lý hết hạn trong transaction riêng.
 */
@Service
public class BookingExpirationService {
    private final BookingRepository bookings;
    private final BookingDetailRepository details;
    private final Clock clock;
    private final com.bcm.repository.PaymentTransactionRepository payments;
    private final PaymentInFlightPolicy inFlightPolicy;

    /**
     * Nhận repository và đồng hồ để kiểm tra hạn giữ chỗ trong từng transaction.
     */
    public BookingExpirationService(BookingRepository bookings, BookingDetailRepository details,
                                    @Qualifier("bookingExpirationClock") Clock clock,
                                    com.bcm.repository.PaymentTransactionRepository payments,
                                    PaymentInFlightPolicy inFlightPolicy) {
        this.bookings = bookings;
        this.details = details;
        this.clock = clock;
        this.payments = payments;
        this.inFlightPolicy = inFlightPolicy;
    }

    /**
     * Chọn các lượt có khả năng đến hạn để bộ lập lịch xử lý theo lô.
     */
    @Transactional(readOnly = true)
    public List<UUID> findCandidates() {
        return bookings.findExpirationCandidates(BookingStatus.PENDING, LocalDateTime.now(clock));
    }

    /**
     * Khóa và kiểm tra lại lượt đặt trước khi đổi trạng thái hết hạn và xóa chi tiết chiếm chỗ.
     */
    @Transactional
    public boolean expireBooking(UUID bookingId) {
        var booking = bookings.findByIdForExpiration(bookingId).orElse(null);
        // ID ứng viên chỉ dùng để tìm bản ghi. Đọc thời gian và trạng thái hiện tại sau khi khóa Booking.
        if (booking == null || booking.getStatus() != BookingStatus.PENDING) {
            return false;
        }
        var now = LocalDateTime.now(clock);
        boolean originalDue = booking.getExpiresAt() != null && !booking.getExpiresAt().isAfter(now);
        boolean checkoutDue = booking.getCheckoutReleaseAt() != null && !booking.getCheckoutReleaseAt().isAfter(now);
        if (payments.existsByBookingIdAndStatus(bookingId, com.bcm.entity.PaymentStatus.SUCCESS)) return false;
        if (!originalDue && (!checkoutDue || payments.existsByBookingIdAndStatus(bookingId, com.bcm.entity.PaymentStatus.PENDING)
                || payments.existsByBookingIdAndStatus(bookingId, com.bcm.entity.PaymentStatus.SUCCESS))) return false;
        // Khi quá hạn ban đầu mà thanh toán vẫn đang xử lý, cần giữ chỗ trong khoảng
        // chờ để callback đến muộn từ cổng thanh toán vẫn chốt được lượt đặt, bảo đảm khách
        // đã trả tiền vẫn có sân. Hết khoảng chờ, giao dịch cũ không còn giữ sân.
        if (originalDue && inFlightPolicy.inFlight(booking, now)) return false;
        bookings.updateExpirationStatus(bookingId, BookingStatus.EXPIRED);
        details.deleteAllForExpiredBooking(bookingId);
        return true;
    }
}
