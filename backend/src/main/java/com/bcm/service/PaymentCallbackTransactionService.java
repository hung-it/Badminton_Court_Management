package com.bcm.service;

import com.bcm.entity.BookingStatus;
import com.bcm.entity.PaymentStatus;
import com.bcm.entity.PaymentTransaction;
import com.bcm.repository.BookingRepository;
import com.bcm.repository.PaymentTransactionRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Xử lý tiền nhận từ callback trong transaction, kiểm tra tính nhất quán và ghi giao dịch hoặc điều chỉnh trạng thái.
 */
@Service
public class PaymentCallbackTransactionService {
    /**
     * Kết quả đối soát nội bộ dùng để chọn phản hồi cho cổng thanh toán.
     */
    public enum Result {
        SUCCESS, ALREADY_CONFIRMED, NOT_FOUND, INVALID_AMOUNT, IGNORED,
        LATE_EXPIRED, NOT_PAYABLE, CONFLICT, TRANSACTION_ID_CONFLICT,
        INVALID_SIGNATURE, INVALID_DATA, UNAVAILABLE, SYSTEM_ERROR
    }
    /**
     * Kết quả tìm lượt đặt từ thông báo thanh toán, hoặc lý do từ chối nếu không thể ghép.
     */
    public record Resolution(UUID bookingId, Result rejection) { }
    private final PaymentTransactionRepository payments;
    private final BookingRepository bookings;
    private final Clock clock;
    private final PaymentInFlightPolicy inFlightPolicy;

    /**
     * Nhận các thành phần phụ thuộc và cấu hình dùng cho nghiệp vụ của lớp.
     */
    public PaymentCallbackTransactionService(PaymentTransactionRepository payments, BookingRepository bookings,
                                            @Qualifier("bookingExpirationClock") Clock clock,
                                            PaymentInFlightPolicy inFlightPolicy) {
        this.payments = payments;
        this.bookings = bookings;
        this.clock = clock;
        this.inFlightPolicy = inFlightPolicy;
    }

    /**
     * Tìm lượt đặt tương ứng với mã lần thử trong thông báo thanh toán hoặc xác định lý do từ chối.
     */
    @Transactional(readOnly = true)
    public Resolution resolve(PaymentNotification notification) {
        var payment = payments.findById(notification.attemptId()).orElse(null);
        Result invalid = validate(payment, notification);
        return invalid != null ? new Resolution(null, invalid) : new Resolution(payment.getBooking().getId(), null);
    }

    /**
     * Khóa lượt đặt và giao dịch, đối chiếu số tiền và ghi kết quả đối soát trong cùng transaction.
     */
    @Transactional
    public Result settle(PaymentNotification notification, UUID bookingId) {
        // Khóa Booking trước bằng cùng truy vấn với luồng hết hạn, rồi khóa Payment. Chưa nạp hai thực thể tại đây.
        var booking = bookings.findByIdForExpiration(bookingId).orElse(null);
        if (booking == null) { return Result.NOT_FOUND; }
        var payment = payments.findByIdForCallback(notification.attemptId()).orElse(null);
        Result invalid = validate(payment, notification);
        if (invalid != null) { return invalid; }
        if (!bookingId.equals(payment.getBooking().getId())) { return Result.NOT_FOUND; }
        if (!notification.providerSuccess()) {
            if (notification.terminalFailure() && payment.getStatus() == PaymentStatus.PENDING) {
                payment.setStatus(PaymentStatus.FAILED);
                if (payment.getNote() == null || !payment.getNote().startsWith("RECONCILIATION_REQUIRED")) {
                    payment.setNote("Verified VNPay terminal failure/cancellation; no receipt confirmed");
                }
                payments.flush();
            }
            return Result.IGNORED;
        }
        if (payment.getStatus() == PaymentStatus.SUCCESS) {
            boolean same = Objects.equals(payment.getTransactionId(), notification.transactionId())
                    && Objects.equals(payment.getTransactionDate(), notification.transactionDate());
            return same && booking.getStatus() != BookingStatus.PENDING && booking.getStatus() != BookingStatus.EXPIRED
                    ? Result.ALREADY_CONFIRMED : Result.CONFLICT;
        }
        // Lượt đặt EXPIRED đã kết thúc. Lượt PENDING quá hạn vẫn có thể chốt thanh toán
        // trong khoảng chờ, khi thanh toán đang xử lý hoặc callback đến muộn.
        // Chấp nhận khoản thu đã xác minh trong khoảng này để tránh thu tiền khi chỗ đã mất.
        if (booking.getStatus() == BookingStatus.EXPIRED
                || (booking.getStatus() == BookingStatus.PENDING && booking.getExpiresAt() != null
                && !booking.getExpiresAt().isAfter(LocalDateTime.now(clock))
                && !inFlightPolicy.inFlight(booking, LocalDateTime.now(clock)))) {
            recordUnsettledReceipt(payment, notification);
            return Result.LATE_EXPIRED;
        }
        if (payment.getStatus() != PaymentStatus.PENDING || payment.getTransactionId() != null
                || payment.getTransactionDate() != null) {
            recordUnsettledReceipt(payment, notification);
            return Result.NOT_PAYABLE;
        }
        if (booking.getStatus() != BookingStatus.PENDING || booking.getExpiresAt() == null) {
            recordUnsettledReceipt(payment, notification);
            return Result.NOT_PAYABLE;
        }
        if (payment.getAmount().compareTo(booking.getFinalAmount()) != 0) { return Result.INVALID_AMOUNT; }
        if (payments.existsByBookingIdAndStatus(bookingId, PaymentStatus.SUCCESS)) {
            recordUnsettledReceipt(payment, notification);
            return Result.CONFLICT;
        }
        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setTransactionId(notification.transactionId());
        payment.setTransactionDate(notification.transactionDate());
        booking.setStatus(BookingStatus.PAID);
        payments.flush(); // Trùng mã giao dịch hoặc lỗi lưu dữ liệu sẽ rollback cả hai cập nhật thực thể.
        return Result.SUCCESS;
    }

    /**
     * Ghi nhận khoản cổng báo đã thu nhưng lượt đặt không thể được xác nhận bình thường.
     */
    private void recordUnsettledReceipt(PaymentTransaction payment, PaymentNotification notification) {
        payment.setNote("RECONCILIATION_REQUIRED: verified VNPay receipt; transaction=" + notification.transactionId()
                + "; amount=" + notification.amount() + "; date=" + notification.transactionDate()
                + "; booking not confirmed. Manual investigation required; no automatic refund.");
        payments.flush();
    }

    /**
     * Đối chiếu thông báo với lần thử đã lưu trước khi cập nhật trạng thái và số tiền.
     */
    private Result validate(PaymentTransaction payment, PaymentNotification notification) {
        if(notification.amount()==null || notification.amount().signum()<=0) return Result.INVALID_AMOUNT;
        if(notification.providerSuccess() && notification.transactionDate()==null) return Result.INVALID_DATA;
        if (payment == null || payment.getBooking() == null || payment.getInvoice() != null
                || payment.getPaymentMethod() != notification.method()) { return Result.NOT_FOUND; }
        if (payment.getAmount().compareTo(notification.amount()) != 0) { return Result.INVALID_AMOUNT; }
        return null;
    }
}
