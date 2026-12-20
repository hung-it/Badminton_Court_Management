package com.bcm.service;

import com.bcm.dto.request.UpdateBookingRequest;
import com.bcm.dto.response.BookingHistoryDetailResponse;
import com.bcm.entity.*;
import com.bcm.exception.*;
import com.bcm.repository.*;
import com.bcm.security.CurrentCustomerService;
import jakarta.validation.Validator;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Sửa lịch chơi hoặc thông tin liên hệ khi chủ lượt đặt được phép thay đổi và lượt đặt còn chỉnh sửa được.
 */
@Service
public class BookingModificationService {
    private final BookingRepository bookings;
    private final BookingDetailRepository details;
    private final CourtRepository courts;
    private final TimeSlotRepository slots;
    private final PaymentTransactionRepository payments;
    private final CurrentCustomerService customer;
    private final BookingHistoryService history;
    private final Validator validator;
    private final Clock clock;
    private final BookingPromotionService promotions;

    /**
     * Nhận các thành phần phụ thuộc và cấu hình dùng cho nghiệp vụ của lớp.
     */
    public BookingModificationService(
            BookingRepository bookings,
            BookingDetailRepository details,
            CourtRepository courts,
            TimeSlotRepository slots,
            PaymentTransactionRepository payments,
            CurrentCustomerService customer,
            BookingHistoryService history,
            Validator validator,
            @Qualifier("bookingExpirationClock") Clock clock,
            BookingPromotionService promotions) {
        this.bookings = bookings;
        this.details = details;
        this.courts = courts;
        this.slots = slots;
        this.payments = payments;
        this.customer = customer;
        this.history = history;
        this.validator = validator;
        this.clock = clock;
        this.promotions = promotions;
    }

    /**
     * Đổi danh sách khung chơi trong transaction, kiểm tra chủ lượt đặt, trạng thái chỉnh sửa và xung đột khung giờ.
     */
    @Transactional
    public BookingHistoryDetailResponse updateDetails(
            UUID bookingId, UpdateBookingRequest request) {
        validate(request);
        var booking = lockOwned(bookingId);
        requireEditable(booking);
        // Giữ nguyên giá khi đã có bất kỳ giao dịch thanh toán nào, kể cả đã kết thúc. URL đã ký cũ
        // không được gắn với lượt đặt sân đã đổi số tiền hoặc khung giờ.
        if (payments.existsByBookingId(bookingId)) {
            throw new DuplicateResourceException(
                    "PAYMENT_ATTEMPT_EXISTS: Booking details are locked after payment initiation");
        }
        // Chỉ đọc ID. Nạp Court trước qua chi tiết có thể giữ dữ liệu cũ trong persistence context
        // nếu có cập nhật dữ liệu danh mục commit trong lúc yêu cầu đang chờ khóa.
        var courtIds = details.findCourtIdsForBooking(bookingId);
        if (courtIds.size() != 1) {
            throw new DuplicateResourceException(
                    "Only a single-court booking can be edited in checkout");
        }
        if (new HashSet<>(request.timeSlotIds()).size() != request.timeSlotIds().size()) {
            throw new BadRequestException("Duplicate time slots are not allowed");
        }
        // Dùng cùng khóa Court như createBooking. Khóa Booking trước rồi đến Court, không khóa thêm Booking đã có.
        var court = courts.findAllForBookingWithLock(courtIds).get(0);
        requireEditable(booking); // Thời gian chờ khóa Court không được làm yêu cầu chỉnh sửa quá hạn trở thành hợp lệ.
        if (court.getStatus() != CourtStatus.AVAILABLE
                || court.getDeletedAt() != null
                || court.getBasePrice().signum() <= 0) {
            throw new BadRequestException("Court is not available for booking");
        }
        var selected = slots.findForBookingWithLock(request.timeSlotIds());
        if (selected.size() != request.timeSlotIds().size())
            throw new BadRequestException("Invalid time slot");
        var original = details.findHistoryDetails(bookingId);
        // Biểu mẫu một ngày sẽ thay thế toàn bộ chi tiết, kể cả các buổi khác trong tháng.
        if (original.stream().map(d -> d.getBookingDate()).distinct().count() > 1) {
            throw new DuplicateResourceException("Không thể sửa lịch nhiều ngày bằng biểu mẫu một ngày.");
        }
        if (!details.findConflictingReplacementSlots(
                        bookingId, request.bookingDate(), court.getId(), request.timeSlotIds())
                .isEmpty()) {
            throw new DuplicateResourceException("This time slot is already booked");
        }
        var retained =
                original.stream()
                        .filter(d -> d.getBookingDate().equals(request.bookingDate()))
                        .collect(
                                Collectors.toMap(
                                        d -> d.getTimeSlot().getId(), BookingDetail::getPrice));
        var replacements = new ArrayList<BookingDetail>();
        BigDecimal total = new BigDecimal("0.00");
        for (var slot : selected) {
            if (!request.bookingDate()
                    .atTime(slot.getStartTime())
                    .isAfter(
                            LocalDateTime.ofInstant(
                                    clock.instant(), ZoneId.of("Asia/Ho_Chi_Minh")))) {
                throw new BadRequestException(
                        "Booking time must be in the future (Asia/Ho_Chi_Minh)");
            }
            // Giữ giá đã chốt của các tổ hợp giữ nguyên. Chỉ các tổ hợp mới dùng
            // giá hiện tại trong danh mục.
            var price =
                    retained.getOrDefault(
                            slot.getId(),
                            court.getBasePrice()
                                    .multiply(slot.getPriceMultiplier())
                                    .setScale(2, RoundingMode.HALF_UP));
            requireMoneyFits(price);
            total = total.add(price);
            var detail = new BookingDetail();
            detail.setBooking(booking);
            detail.setCourt(court);
            detail.setTimeSlot(slot);
            detail.setBookingDate(request.bookingDate());
            detail.setPrice(price);
            replacements.add(detail);
        }
        requireMoneyFits(total);
        requireEditable(booking);
        // Chỉ xóa sau khi đã kiểm tra dữ liệu thay thế trong lúc giữ khóa. Cả thao tác xóa lẫn
        // thêm đều rollback nếu vi phạm ràng buộc duy nhất của khung giờ lúc flush hoặc commit.
        details.deleteForReplacement(bookingId);
        booking.setCourtFee(total);
        var quote = promotions.calculate(booking, booking.getRequestedVoucher());
        requireEditable(booking);
        booking.setDiscountAmount(quote.discountAmount());
        booking.setPromotionCode(quote.promotionCode());
        booking.setRequestedVoucher(quote.requestedVoucher());
        details.saveAllAndFlush(replacements);
        return history.detail(bookingId);
    }

    /**
     * Trả thông tin người liên hệ của lượt đặt mà khách hiện tại được quyền xem.
     */
    @Transactional(readOnly = true)
    public com.bcm.dto.response.BookingContactResponse getContact(UUID bookingId) {
        UUID trustedCustomer = customer.requireCustomerId();
        var booking =
                bookings.findById(bookingId)
                        .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
        if (!trustedCustomer.equals(booking.getCustomer().getId()))
            throw new AccessDeniedException("Booking not owned");
        return contactOf(booking);
    }

    /**
     * Lưu thông tin người liên hệ riêng của lượt đặt sau khi kiểm tra quyền và trạng thái.
     */
    @Transactional
    public com.bcm.dto.response.BookingContactResponse updateContact(
            UUID bookingId, com.bcm.dto.request.UpdateBookingContactRequest request) {
        validate(request);
        var booking = lockOwned(bookingId);
        requireEditable(booking);
        if (payments.existsByBookingId(bookingId)) {
            throw new DuplicateResourceException(
                    "PAYMENT_ATTEMPT_EXISTS: Booking contact is locked after payment initiation");
        }
        booking.setContactFullName(request.fullName());
        booking.setContactPhone(request.phone());
        return contactOf(booking);
    }

    /**
     * Chuyển thông tin liên hệ đã lưu trên lượt đặt thành dữ liệu phản hồi cho frontend.
     */
    private com.bcm.dto.response.BookingContactResponse contactOf(Booking booking) {
        var profile = booking.getCustomer();
        return new com.bcm.dto.response.BookingContactResponse(
                booking.getContactFullName() == null
                        ? profile.getFullName()
                        : booking.getContactFullName(),
                booking.getContactPhone() == null ? profile.getPhone() : booking.getContactPhone(),
                profile.getUser().getEmail());
    }

    /**
     * Đọc và khóa lượt đặt sau khi kiểm tra mã hồ sơ khách đang đăng nhập.
     */
    private Booking lockOwned(UUID bookingId) {
        UUID trustedCustomer = customer.requireCustomerId();
        var booking =
                bookings.findByIdForExpiration(bookingId)
                        .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
        if (!trustedCustomer.equals(booking.getCustomer().getId()))
            throw new AccessDeniedException("Booking not owned");
        return booking;
    }

    /**
     * Chặn sửa lượt đặt đã hết hạn, đã thu tiền hoặc thuộc trạng thái không còn chỉnh sửa được.
     */
    private void requireEditable(Booking booking) {
        if (booking.getStatus() == BookingStatus.EXPIRED
                || (booking.getStatus() == BookingStatus.PENDING
                        && (booking.getExpiresAt() == null
                                || !booking.getExpiresAt().isAfter(LocalDateTime.now(clock))))) {
            throw new DuplicateResourceException("BOOKING_EXPIRED: Booking deadline has passed");
        }
        if (booking.getStatus() != BookingStatus.PENDING)
            throw new DuplicateResourceException("Only PENDING bookings can be edited");
    }

    /**
     * Kiểm tra tính hợp lệ của yêu cầu đổi lịch trước khi thay thế chi tiết và chốt lại tiền sân.
     */
    private void validate(Object request) {
        if (request == null || !validator.validate(request).isEmpty())
            throw new BadRequestException("Invalid booking update");
    }

    /**
     * Kiểm tra số tiền chốt giá nằm trong phạm vi của cột PostgreSQL trước khi lưu.
     */
    private void requireMoneyFits(BigDecimal amount) {
        if (amount.signum() < 0 || amount.precision() > 10)
            throw new BadRequestException("Booking price exceeds NUMERIC(10,2) capacity");
    }
}
