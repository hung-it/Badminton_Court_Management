package com.bcm.service;

import com.bcm.dto.request.CreatePaymentAttemptRequest;
import com.bcm.dto.response.PaymentAttemptResponse;
import com.bcm.entity.BookingStatus;
import com.bcm.entity.Booking;
import com.bcm.entity.PaymentStatus;
import jakarta.validation.Validator;
import com.bcm.entity.PaymentTransaction;
import com.bcm.exception.BadRequestException;
import com.bcm.exception.DuplicateResourceException;
import com.bcm.exception.ResourceNotFoundException;
import com.bcm.repository.BookingRepository;
import com.bcm.repository.PaymentTransactionRepository;
import com.bcm.security.CurrentCustomerService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Tạo hoặc dùng lại lần thử thanh toán của lượt đặt và kiểm tra lại điều kiện trước khi gửi đến cổng.
 */
@Service
public class PaymentAttemptService {
    private final BookingRepository bookings;
    private final PaymentTransactionRepository payments;
    private final PaymentGatewayPreparation gateway;
    private final Clock clock;
    private final CurrentCustomerService currentCustomer;
    private final Validator validator;
    private final BookingPromotionService promotions;

    /**
     * Nhận các thành phần phụ thuộc và cấu hình dùng cho nghiệp vụ của lớp.
     */
    public PaymentAttemptService(BookingRepository bookings, PaymentTransactionRepository payments,
                                 PaymentGatewayPreparation gateway,
                                 @Qualifier("bookingExpirationClock") Clock clock,
                                 CurrentCustomerService currentCustomer, Validator validator, BookingPromotionService promotions) {
        this.bookings = bookings;
        this.payments = payments;
        this.gateway = gateway;
        this.clock = clock;
        this.currentCustomer = currentCustomer;
        this.validator = validator;
        this.promotions = promotions;
    }

    /**
     * Tạo lần thử thanh toán mới sau khi xác thực chủ lượt và điều kiện thanh toán.
     */
    @Transactional
    public PaymentAttemptResponse createAttempt(UUID bookingId, CreatePaymentAttemptRequest request) {
        return createOrReuse(bookingId, request, false, () -> { });
    }

    /**
     * Tạo hoặc dùng lại lần thử tương thích để xử lý trường hợp khách khởi tạo lại thanh toán.
     */
    @Transactional
    public PaymentAttemptResponse createOrReuseAttempt(UUID bookingId, CreatePaymentAttemptRequest request,
                                                       Runnable validateConfiguration) {
        return createOrReuse(bookingId, request, true, validateConfiguration);
    }

    /**
     * Khóa lượt đặt, kiểm tra tiền và trạng thái, sau đó chọn lần thử cũ phù hợp hoặc lưu lần thử mới.
     */
    private PaymentAttemptResponse createOrReuse(UUID bookingId, CreatePaymentAttemptRequest request, boolean reuse,
                                                Runnable validateConfiguration) {
        if (bookingId == null || request == null) {
            throw new BadRequestException("Booking ID and payment method are required");
        }
        gateway.validateMethod(request.getPaymentMethod());
        if (!validator.validate(request).isEmpty()) {
            throw new BadRequestException("Valid payment method is required");
        }
        UUID trustedCustomerId = currentCustomer.requireCustomerId();
        // Dùng lại khóa hàng Booking, giữ nguyên truy vấn và thứ tự khóa của luồng hết hạn.
        var booking = bookings.findByIdForExpiration(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingId));
        requireOwner(booking, trustedCustomerId);
        // Kiểm tra cấu hình tại chỗ sau khi xác nhận quyền sở hữu và trước khi lưu dữ liệu.
        requireEligible(booking);
        validateConfiguration.run();
        if (reuse) {
            var pending = payments.findFirstByBookingIdAndStatusOrderByCreatedAtAscIdAsc(bookingId, PaymentStatus.PENDING);
            if (pending.isPresent()) {
                var existing = pending.get();
                if (existing.getInvoice() != null || existing.getPaymentMethod() != request.getPaymentMethod()) {
                    throw new DuplicateResourceException("A PENDING payment attempt exists with a different method or target");
                }

                return response(existing, booking);
            }
        }
        // Khóa Booking buộc các yêu cầu thanh toán cạnh tranh phải chạy tuần tự.
        if (payments.existsByBookingIdAndStatus(bookingId, PaymentStatus.PENDING)) {
            throw new DuplicateResourceException("A PENDING payment attempt already exists for this booking");
        }
        var payment = new PaymentTransaction();
        payment.setBooking(booking);
        payment.setPaymentMethod(request.getPaymentMethod());
        payment.setStatus(PaymentStatus.PENDING);
        promotions.validatePayment(booking);
        payment.setAmount(booking.getFinalAmount());
        // Hóa đơn, mã giao dịch và ngày giao dịch vẫn là NULL vì chưa có kết quả từ cổng thanh toán.

        payments.saveAndFlush(payment);
        return response(payment, booking);
    }

    /**
     * Kiểm tra lại trạng thái lần thử và lượt đặt ngay trước khi tạo thông tin thanh toán gửi khách.
     */
    @Transactional
    public PaymentAttemptResponse recheckForInitiation(UUID attemptId) {
        UUID trustedCustomerId = currentCustomer.requireCustomerId();
        // Chỉ đọc ID đích trước khi khóa. Đọc trạng thái thanh toán hiện tại sau khi khóa Booking.
        UUID bookingId = payments.findBookingIdForInitiation(attemptId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking payment attempt not found"));
        var booking = bookings.findByIdForExpiration(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
        requireOwner(booking, trustedCustomerId);
        requireEligible(booking);
        var payment = payments.findById(attemptId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment attempt not found"));
        if (payment.getStatus() != PaymentStatus.PENDING || payment.getInvoice() != null) {
            throw new BadRequestException("Payment attempt must be PENDING and target a booking");
        }
        return response(payment, booking);
    }

    /**
     * Từ chối yêu cầu nếu lượt đặt không thuộc hồ sơ khách đã xác thực.
     */
    private void requireOwner(Booking booking, UUID trustedCustomerId) {
        if (!booking.getCustomer().getId().equals(trustedCustomerId)) {
            throw new AccessDeniedException("Booking not owned");
        }
    }

    /**
     * Kiểm tra trạng thái và thời hạn của lượt đặt trước khi cho thanh toán.
     */
    private void requireEligible(Booking booking) {
        if (booking.getCheckoutReleaseAt() != null
                && !booking.getCheckoutReleaseAt().isAfter(LocalDateTime.now(clock))
                && !payments.existsByBookingIdAndStatus(booking.getId(), PaymentStatus.PENDING)) {
            throw new DuplicateResourceException("BOOKING_EXPIRED: Checkout release deadline has passed");
        }
        if (booking.getFinalAmount() == null || booking.getFinalAmount().signum() <= 0) {
            throw new BadRequestException("Booking amount must be positive");
        }
        if (booking.getStatus() != BookingStatus.PENDING || booking.getExpiresAt() == null
                || !booking.getExpiresAt().isAfter(LocalDateTime.now(clock))) {
            throw new BadRequestException("Booking must be PENDING and before its payment deadline");
        }
        if (payments.existsByBookingIdAndStatus(booking.getId(), PaymentStatus.SUCCESS)) {
            throw new DuplicateResourceException("Booking already has a successful payment; reconciliation required");
        }
        // Bắt đầu hoặc tiếp tục thanh toán sẽ hủy lịch giải phóng sớm dưới cùng khóa Booking.
        // Hạn thanh toán ban đầu 10 phút giữ nguyên.
        booking.setCheckoutReleaseAt(null);
    }

    /**
     * Chuyển lần thử và thông tin lượt đặt thành dữ liệu trả về cho frontend.
     */
    private PaymentAttemptResponse response(PaymentTransaction payment, Booking booking) {
        var preparation = gateway.prepare(payment.getPaymentMethod(), payment.getId(), payment.getAmount());
        return new PaymentAttemptResponse(payment.getId(), booking.getId(), payment.getPaymentMethod(),
                payment.getStatus(), payment.getAmount(), booking.getExpiresAt(), preparation,
                booking.getStatus());
    }
}
