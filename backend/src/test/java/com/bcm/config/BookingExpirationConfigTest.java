package com.bcm.config;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

/** Hồi quy P2.1: cố định đồng hồ nghiệp vụ theo múi giờ đã cấu hình, độc lập với múi giờ JVM. */
class BookingExpirationConfigTest {

    @Test
    void clockIsPinnedToDefaultBusinessZone() {
        assertThat(new BookingExpirationConfig().bookingExpirationClock("Asia/Ho_Chi_Minh").getZone())
                .isEqualTo(ZoneId.of("Asia/Ho_Chi_Minh"));
    }

    @Test
    void clockHonorsTimeZoneOverride() {
        assertThat(new BookingExpirationConfig().bookingExpirationClock("UTC").getZone())
                .isEqualTo(ZoneId.of("UTC"));
        Clock clock = new BookingExpirationConfig().bookingExpirationClock("Asia/Ho_Chi_Minh");
        assertThat(clock.withZone(ZoneId.of("UTC")).getZone()).isEqualTo(ZoneId.of("UTC"));
        // withZone không được làm thay đổi đồng hồ cố định ban đầu.
        assertThat(clock.getZone()).isEqualTo(ZoneId.of("Asia/Ho_Chi_Minh"));
    }
}
