package com.bcm.service;

import com.bcm.entity.Booking;
import com.bcm.entity.BookingStatus;
import com.bcm.entity.PaymentStatus;
import com.bcm.exception.DuplicateResourceException;
import com.bcm.exception.ResourceNotFoundException;
import com.bcm.repository.BookingRepository;
import com.bcm.repository.PaymentTransactionRepository;
import com.bcm.security.CurrentCustomerService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Xử lý thời điểm giữ hoặc giải phóng chỗ khi khách rời hoặc quay lại bước thanh toán.
 */
@Service
public class CheckoutHoldService {
    private final BookingRepository bookings;
    private final PaymentTransactionRepository payments;
    private final CurrentCustomerService customer;
    private final BookingExpirationService expiration;
    private final Clock clock;
    private final com.bcm.repository.BookingDetailRepository details;

    /**
     * Nhận các thành phần phụ thuộc và cấu hình dùng cho nghiệp vụ của lớp.
     */
    public CheckoutHoldService(
            BookingRepository bookings,
            PaymentTransactionRepository payments,
            CurrentCustomerService customer,
            BookingExpirationService expiration,
            @Qualifier("bookingExpirationClock") Clock clock,
            com.bcm.repository.BookingDetailRepository details) {
        this.bookings = bookings;
        this.payments = payments;
        this.customer = customer;
        this.expiration = expiration;
        this.clock = clock;
        this.details = details;
    }

    /**
     * Cập nhật mốc có thể giải phóng giữ chỗ khi khách rời bước thanh toán.
     */
    @Transactional
    public State leave(UUID id) {
        var booking = lockOwned(id);
        var now = LocalDateTime.now(clock);
        if (booking.getStatus() == BookingStatus.PENDING
                && !protectedPayment(id)
                && booking.getCheckoutReleaseAt() == null) {
            booking.setCheckoutReleaseAt(
                    now.plusSeconds(60).isBefore(booking.getExpiresAt())
                            ? now.plusSeconds(60)
                            : booking.getExpiresAt());
        }
        // Gọi rời trang nhiều lần vẫn giữ hạn của lần đầu, kể cả khi hạn đó đã qua.
        return state(booking);
    }

    /**
     * Cho khách tiếp tục lượt giữ chỗ nếu lượt đặt vẫn còn hiệu lực.
     */
    @Transactional
    public State resume(UUID id) {
        var booking = lockOwned(id);
        if (expiration.expireBooking(id)) {
            return new State(
                    id,
                    BookingStatus.EXPIRED,
                    booking.getExpiresAt(),
                    booking.getCheckoutReleaseAt());
        }
        if (booking.getStatus() == BookingStatus.PENDING) booking.setCheckoutReleaseAt(null);
        return state(booking);
    }

    // Chỉ xác nhận tham chiếu cũ. Tạo lượt đặt mới không được giải phóng chỗ đang giữ này.
    /**
     * Khóa và kiểm tra quyền đối với lượt giữ chỗ được tham chiếu khi khách đổi lựa chọn.
     */
    @Transactional
    public Booking lockReplacement(UUID id) {
        var booking = lockOwned(id);
        // Lượt đã giải phóng không cần cập nhật. Giữ nguyên lịch sử, kể cả giao dịch đến muộn.
        // Callback đã có kiểm tra EXPIRED để ngăn khôi phục lượt đặt này.
        if (booking.getStatus() == BookingStatus.EXPIRED) return booking;
        if (booking.getStatus() != BookingStatus.PENDING
                || protectedPayment(id)
                || booking.getCheckoutReleaseAt() == null) {
            throw new DuplicateResourceException("Booking is not eligible for hold replacement");
        }
        return booking;
    }

    /**
     * Tính các mốc thời gian mà frontend cần để theo dõi lượt giữ chỗ khi chọn lại sân.
     */
    @Transactional
    public ReplacementHold replacementHold(UUID id) {
        var booking = lockOwned(id);
        var held =
                booking.getStatus() == BookingStatus.PENDING
                        ? details.findHistoryDetails(id).stream()
                                .map(
                                        d ->
                                                new com.bcm.dto.response.BookingResponse.Detail(
                                                        d.getBookingDate(),
                                                        d.getCourt().getId(),
                                                        d.getTimeSlot().getId(),
                                                        d.getPrice()))
                                .toList()
                        : java.util.List.<com.bcm.dto.response.BookingResponse.Detail>of();
        // Giữ tương thích với client cũ. Không cấp quyền xem lớp dữ liệu lịch trống riêng tư.
        return new ReplacementHold(id, false, held);
    }

    /**
     * Khóa lượt đặt thuộc về hồ sơ khách đang đăng nhập.
     */
    private Booking lockOwned(UUID id) {
        var owner = customer.requireCustomerId();
        var booking =
                bookings.findByIdForExpiration(id)
                        .orElseThrow(
                                () -> new ResourceNotFoundException("Booking not found: " + id));
        if (!booking.getCustomer().getId().equals(owner))
            throw new AccessDeniedException("Booking not owned");
        return booking;
    }

    /**
     * Kiểm tra còn giao dịch thanh toán đang được bảo vệ trong thời gian chờ phản hồi hay không.
     */
    private boolean protectedPayment(UUID id) {
        return payments.existsByBookingIdAndStatus(id, PaymentStatus.PENDING)
                || payments.existsByBookingIdAndStatus(id, PaymentStatus.SUCCESS);
    }

    /**
     * Tạo dữ liệu phản hồi về trạng thái và các mốc thời gian của lượt giữ chỗ.
     */
    private State state(Booking booking) {
        return new State(
                booking.getId(),
                booking.getStatus(),
                booking.getExpiresAt(),
                booking.getCheckoutReleaseAt());
    }

    /**
     * Trạng thái lượt giữ chỗ và các mốc thời gian để frontend biết có thể tiếp tục thanh toán hay không.
     */
    public record State(
            UUID bookingId,
            BookingStatus status,
            LocalDateTime expiresAt,
            LocalDateTime checkoutReleaseAt) {}

    /**
     * Thông tin về lượt giữ chỗ đang được tham chiếu trong luồng đổi lựa chọn.
     */
    public record ReplacementHold(
            UUID bookingId,
            boolean replaceable,
            java.util.List<com.bcm.dto.response.BookingResponse.Detail> details) {}
}
