package com.bcm.security;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/**
 * Tìm hồ sơ nhân viên của người dùng đã xác thực.
 *
 * <p>Principal từ JWT chứa {@code users.id}, còn {@code invoices.created_by} tham chiếu
 * đến {@code staffs.id}. Service ánh xạ hai ID để hóa đơn ghi đúng nhân viên
 * thực tế thu tiền, thay vì dùng ID do client cung cấp.
 */
@Service
@RequiredArgsConstructor
public class CurrentStaffService {

    private final JdbcTemplate jdbc;

    /**
     * Lấy mã người dùng đã xác thực để dùng làm danh tính kiểm toán.
     */
    public UUID requireUserId() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()
                || !(auth.getPrincipal() instanceof UserPrincipal principal)
                || auth.getAuthorities().stream().noneMatch(a -> java.util.Set.of("ROLE_ADMIN", "ROLE_STAFF").contains(a.getAuthority())))
            throw new org.springframework.security.access.AccessDeniedException("Authenticated ADMIN/STAFF required");
        UUID userId = UUID.fromString(principal.getId());
        if (!Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM users WHERE id=? AND deleted_at IS NULL)", Boolean.class, userId)))
            throw new org.springframework.security.access.AccessDeniedException("Inactive actor");
        if (auth.getAuthorities().stream().noneMatch(a -> a.getAuthority().equals("ROLE_ADMIN"))
                && findStaffIdByUserId(userId).isEmpty())
            throw new org.springframework.security.access.AccessDeniedException("Active staff profile required");
        return userId;
    }

    /**
     * @return {@code staffs.id} của người dùng đã xác thực, hoặc Optional rỗng khi tài khoản
     *         không có hồ sơ nhân viên đang hoạt động.
     */
    @Transactional(readOnly = true)
    public Optional<UUID> currentStaffId() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            return Optional.empty();
        }
        UUID userId;
        try {
            userId = UUID.fromString(principal.getId());
        } catch (IllegalArgumentException | NullPointerException ex) {
            return Optional.empty();
        }
        return findStaffIdByUserId(userId);
    }

    /**
     * Tra cứu mã hồ sơ nhân viên đang hoạt động theo khóa của tài khoản.
     */
    @Transactional(readOnly = true)
    public Optional<UUID> findStaffIdByUserId(UUID userId) {
        return jdbc.query(
                "SELECT id FROM staffs WHERE user_id = ? AND deleted_at IS NULL",
                (rs, rowNum) -> rs.getObject("id", UUID.class),
                userId).stream().findFirst();
    }
}
