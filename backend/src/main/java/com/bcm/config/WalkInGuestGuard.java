package com.bcm.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Kiểm tra định danh đã cấu hình sau khi DataSeeder hoàn tất. Dừng khởi động nếu cấu hình sai. */
@org.springframework.core.annotation.Order(1)
@RequiredArgsConstructor
public class WalkInGuestGuard implements ApplicationRunner {
    private final com.bcm.security.WalkInGuestIdentity guest;

    /**
     * Xác thực cấu hình khách vãng lai tại lúc khởi động để phát hiện hồ sơ lịch sử không hợp lệ.
     */
    @Override
    public void run(ApplicationArguments args) {
        guest.customerId();
    }
}
