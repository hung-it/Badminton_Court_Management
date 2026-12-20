package com.bcm.service;

import com.bcm.dto.request.CreateBookingRequest;
import com.bcm.dto.response.BookingResponse;
import com.bcm.entity.*;
import com.bcm.exception.BadRequestException;
import com.bcm.exception.DuplicateResourceException;
import com.bcm.exception.ResourceNotFoundException;
import com.bcm.repository.*;
import com.bcm.security.CurrentCustomerService;
import org.springframework.security.access.AccessDeniedException;
import jakarta.validation.Validator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Qualifier;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Tạo lượt đặt và chi tiết trong một transaction. Khóa tài nguyên, kiểm tra trùng lịch và chốt giá từ dữ liệu phía máy chủ.
 */
@Service
public class BookingService {
    private final BookingRepository bookings;
    private final BookingDetailRepository details;
    private final CustomerRepository customers;
    private final CourtRepository courts;
    private final TimeSlotRepository timeSlots;
    private final Validator validator;
    private final Duration holdDuration;
    private final CurrentCustomerService currentCustomer;
    private final Clock clock;
    private final CheckoutHoldService checkoutHolds;
    private final BookingPromotionService promotions;

    /**
     * Nhận repository, đồng hồ và các dịch vụ cần để kiểm tra, chốt giá và lưu lượt đặt.
     */
    public BookingService(BookingRepository bookings, BookingDetailRepository details,
                          CustomerRepository customers, CourtRepository courts,
                          TimeSlotRepository timeSlots, Validator validator,
                          @Value("${booking.hold-duration}") String holdDuration,
                          CurrentCustomerService currentCustomer,
                          @Qualifier("bookingExpirationClock") Clock clock, CheckoutHoldService checkoutHolds, BookingPromotionService promotions) {
        this.promotions=promotions;
        this.bookings = bookings;
        this.details = details;
        this.customers = customers;
        this.courts = courts;
        this.timeSlots = timeSlots;
        this.validator = validator;
        this.currentCustomer = currentCustomer;
        this.clock = clock;
        this.checkoutHolds = checkoutHolds;
        this.holdDuration = Duration.parse(holdDuration);
        if (this.holdDuration.isZero() || this.holdDuration.isNegative()) {
            throw new IllegalArgumentException("booking.hold-duration must be positive");
        }
    }

    /**
     * Xác thực chủ lượt, khóa dữ liệu liên quan, kiểm tra trùng khung giờ rồi tạo lượt giữ chỗ và chốt giá.
     */
    @Transactional
    public BookingResponse createBooking(CreateBookingRequest request) {
        if (request == null) {
            throw new BadRequestException("Booking request is required");
        }
        if (!validator.validate(request).isEmpty()) {
            throw new BadRequestException("customerId and at least one complete booking detail are required");
        }
        UUID trustedCustomerId = currentCustomer.requireCustomerId();
        if (!trustedCustomerId.equals(request.getCustomerId())) {
            throw new AccessDeniedException("Customer mismatch");
        }
        var requestedSlots = new HashSet<SlotKey>();
        for (var item : request.getDetails()) {
            if (!requestedSlots.add(new SlotKey(item.getBookingDate(), item.getCourtId(), item.getTimeSlotId()))) {
                throw new BadRequestException("Duplicate date/court/time slot in request");
            }
        }

        // Thứ tự văn bản UUID chuẩn khớp với thứ tự UUID của PostgreSQL. ORDER BY quyết định thứ tự lấy khóa.
        // Khóa Booking trước rồi đến các Court, cùng thứ tự với sửa lượt đặt, kết toán, thanh toán và xử lý hết hạn.
        if (request.getReplacesBookingId() != null) {
            checkoutHolds.lockReplacement(request.getReplacesBookingId());
        }
        var courtIds = request.getDetails().stream().map(CreateBookingRequest.Detail::getCourtId)
                .distinct().sorted(Comparator.comparing(UUID::toString)).toList();
        var courtById = courts.findAllForBookingWithLock(courtIds)
                .stream().collect(Collectors.toMap(Court::getId, Function.identity()));
        // Lượt đặt mới không giải phóng lượt giữ chỗ trước đó. Chỉ hạn giải phóng hoặc hết hạn
        // của chính lượt đó mới giải phóng được. Chỉ mục duy nhất trên khung giờ chặn trùng cho mọi khách.
        // Dùng lại transaction và cách khóa của luồng đặt nhiều sân. Kiểm tra chi nhánh từ các sân đã khóa.
        UUID branchId = request.getBranchId();
        if (branchId == null) {
            branchId = courtById.values().stream().map(Court::getBranchId).filter(java.util.Objects::nonNull).findFirst().orElse(null);
        }
        if (branchId != null) {
            final UUID selectedBranch = branchId;
            if (!courts.isBranchActive(branchId) || courtById.values().stream().anyMatch(c -> !selectedBranch.equals(c.getBranchId()))) {
                throw new BadRequestException("All courts must belong to the selected active branch");
            }
        }
        // Chưa nạp Court trước truy vấn lấy khóa này. Các kiểm tra bên dưới dùng trạng thái sau khi khóa.
        Customer customer = customers.findById(trustedCustomerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + trustedCustomerId));
        var slotById = timeSlots.findForBookingWithLock(request.getDetails().stream()
                        .map(CreateBookingRequest.Detail::getTimeSlotId).distinct().toList())
                .stream().collect(Collectors.toMap(TimeSlot::getId, Function.identity()));

        Booking booking = new Booking();
        booking.setCustomer(customer);
        booking.setContactFullName(customer.getFullName());
        booking.setContactPhone(customer.getPhone());
        booking.setStatus(BookingStatus.PENDING);
        var bookingDetails = new ArrayList<BookingDetail>();
        BigDecimal total = new BigDecimal("0.00");
        for (var item : request.getDetails()) {
            Court court = courtById.get(item.getCourtId());
            if (court == null) {
                throw new ResourceNotFoundException("Court not found: " + item.getCourtId());
            }
            if (court.getBranchId() != null && !courts.isBranchActive(court.getBranchId())) {
                throw new BadRequestException("Chi nhánh đang đóng cửa, không thể đặt sân");
            }
            if (court.getStatus() != CourtStatus.AVAILABLE || court.getDeletedAt() != null || court.getBasePrice().signum() <= 0) {
                throw new BadRequestException("Court is not available for booking: " + court.getId());
            }
            TimeSlot slot = slotById.get(item.getTimeSlotId());
            if (slot == null) {
                throw new ResourceNotFoundException("Time slot not found: " + item.getTimeSlotId());
            }
            if (!item.getBookingDate().atTime(slot.getStartTime())
                    .isAfter(LocalDateTime.ofInstant(clock.instant(), ZoneId.of("Asia/Ho_Chi_Minh")))) {
                throw new BadRequestException("Booking time must be in the future (Asia/Ho_Chi_Minh)");
            }
            // Quy tắc chốt giá: làm tròn từng chi tiết theo HALF_UP đến 2 chữ số thập phân rồi mới cộng.
            BigDecimal price = court.getBasePrice().multiply(slot.getPriceMultiplier())
                    .setScale(2, RoundingMode.HALF_UP);
            requireMoneyFits(price);
            BookingDetail detail = new BookingDetail();
            detail.setBooking(booking);
            detail.setCourt(court);
            detail.setTimeSlot(slot);
            detail.setBookingDate(item.getBookingDate());
            detail.setPrice(price);
            bookingDetails.add(detail);
            total = total.add(price);
        }
        requireMoneyFits(total);
        // Kiểm tra lại sau khi khóa tất cả Court. Chi tiết đã có vẫn chiếm chỗ dù lượt đặt ở trạng thái nào.
        var dates = request.getDetails().stream().map(CreateBookingRequest.Detail::getBookingDate).distinct().toList();
        var slotIds = request.getDetails().stream().map(CreateBookingRequest.Detail::getTimeSlotId).distinct().toList();
        for (var occupied : details.findOccupiedSlotsForBooking(dates, courtIds, slotIds)) {
            if (requestedSlots.contains(new SlotKey(occupied.getBookingDate(), occupied.getCourtId(), occupied.getTimeSlotId()))) {
                throw new DuplicateResourceException("This time slot is already booked");
            }
        }
        booking.setCourtFee(total);
        promotions.automatic(booking);
        // TIMESTAMP không kèm múi giờ. Dùng giờ địa phương của ứng dụng như các trường kiểm toán hiện có.
        booking.setExpiresAt(LocalDateTime.now(clock).plus(holdDuration));
        bookings.save(booking);
        // Flush kiểm tra ràng buộc của chỉ mục duy nhất trước khi trả kết quả. Có lỗi thì rollback cả lượt đặt lẫn chi tiết.
        details.saveAllAndFlush(bookingDetails);
        return new BookingResponse(booking.getId(), booking.getStatus(), total, booking.getExpiresAt(),
                bookingDetails.stream().map(d -> new BookingResponse.Detail(d.getBookingDate(),
                        d.getCourt().getId(), d.getTimeSlot().getId(), d.getPrice())).toList());
    }

    // NUMERIC(10,2) chứa tối đa 99,999,999.99. Kiểm tra bằng precision của BigDecimal đếm sai
    // số chữ số có nghĩa và có thể lọt giá trị DB từ chối, dẫn đến mã 500 thay vì 400.
    private static final BigDecimal MONEY_MAX = new BigDecimal("99999999.99");

    /**
     * Chặn tiền sân vượt giới hạn lưu trữ trước khi ghi xuống PostgreSQL.
     */
    private void requireMoneyFits(BigDecimal amount) {
        if (amount.compareTo(MONEY_MAX) > 0) {
            throw new BadRequestException("Booking price exceeds NUMERIC(10,2) capacity");
        }
    }

    /**
     * Khóa kết hợp sân, ngày và khung giờ để phát hiện lựa chọn trùng.
     */
    private record SlotKey(LocalDate date, UUID courtId, UUID timeSlotId) { }
}
