package com.bcm.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Xác định tài khoản khách vãng lai được bảo vệ của POS bằng UUID người dùng đã cấu hình, không dựa vào số điện thoại. */
@Component
public class WalkInGuestIdentity {
    private final JdbcTemplate jdbc;
    private final UUID userId;

    /**
     * Nhận các thành phần phụ thuộc và cấu hình dùng cho nghiệp vụ của lớp.
     */
    @org.springframework.beans.factory.annotation.Autowired
    public WalkInGuestIdentity(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.userId = null;
    }

    // Constructor dành cho kiểm thử hoặc tra cứu định danh tài khoản cũ.
    /**
     * Nhận các thành phần phụ thuộc và cấu hình dùng cho nghiệp vụ của lớp.
     */
    public WalkInGuestIdentity(JdbcTemplate jdbc, String historicalId) {
        this.jdbc = jdbc;
        this.userId = UUID.fromString(historicalId);
    }

    /**
     * Lấy mã tài khoản khách vãng lai lịch sử từ cấu hình hoặc dữ liệu đã lưu.
     */
    public UUID userId() {
        if (userId != null) return userId;
        var ids = jdbc.queryForList("SELECT id FROM users WHERE email='guest@bcm.com'", UUID.class);
        return ids.isEmpty() ? new UUID(0, 0) : ids.get(0);
    }

    /**
     * Đối chiếu mã tài khoản với danh tính khách vãng lai lịch sử.
     */
    public boolean isGuest(UUID candidate) {
        return userId().equals(candidate);
    }

    /**
     * Tìm mã hồ sơ khách gắn với tài khoản khách vãng lai dùng trong nghiệp vụ tại quầy.
     */
    public UUID customerId() {
        var ids =
                jdbc.queryForList(
                        "SELECT c.id FROM customers c JOIN users u ON u.id=c.user_id "
                                + "WHERE u.id=? AND u.deleted_at IS NULL AND c.deleted_at IS NULL "
                                + "AND EXISTS (SELECT 1 FROM user_roles ur JOIN roles r ON r.id=ur.role_id WHERE ur.user_id=u.id AND r.role_name='CUSTOMER') "
                                + "AND NOT EXISTS (SELECT 1 FROM user_roles ur JOIN roles r ON r.id=ur.role_id WHERE ur.user_id=u.id AND r.role_name IN ('ADMIN','STAFF'))",
                        UUID.class,
                        userId());
        if (ids.size() != 1)
            throw new IllegalStateException(
                    "Configured POS guest requires one active customer and CUSTOMER-only privileges");
        return ids.get(0);
    }
}
