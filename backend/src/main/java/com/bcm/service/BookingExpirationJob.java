package com.bcm.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Chạy định kỳ để xử lý các lượt giữ chỗ đến hạn và giải phóng khung giờ.
 */
@Component
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "booking.expiration-enabled", havingValue = "true", matchIfMissing = true)
public class BookingExpirationJob {
    private final BookingExpirationService expirationService;

    /**
     * Quét lượt giữ chỗ đến hạn và chuyển từng lượt cho dịch vụ xử lý hết hạn.
     */
    @Scheduled(fixedDelayString = "${booking.expiration-check-interval}",
            initialDelayString = "${booking.expiration-check-interval}")
    public void expireDueBookings() {
        // Không mở transaction bao ngoài. Mỗi lời gọi qua proxy của service tự commit hoặc rollback một lượt đặt sân.
        for (var id : expirationService.findCandidates()) {
            try {
                expirationService.expireBooking(id);
            } catch (RuntimeException ex) {
                // Lượt đặt xử lý lỗi vẫn có thể thử lại. Tiếp tục xử lý các lượt khác.
                log.warn("Could not expire booking {}; will retry on next poll", id, ex);
            }
        }
    }
}
