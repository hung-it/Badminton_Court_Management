package com.bcm.security;

import com.bcm.repository.CustomerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

/** Dùng principal của chủ tài khoản đã xác thực, không tự phân tích JWT hay tạo hồ sơ còn thiếu. */
@Service
@RequiredArgsConstructor
public class CurrentCustomerService {
    private final CustomerRepository customers;

    /**
     * Yêu cầu principal có quyền CUSTOMER và trả mã hồ sơ đang hoạt động gắn với tài khoản đó.
     */
    @Transactional(readOnly = true)
    public UUID requireCustomerId() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof UserPrincipal principal)
                || !principal.isEnabled()
                || authentication.getAuthorities().stream().noneMatch(a -> a.getAuthority().equals("ROLE_CUSTOMER"))) {
            throw new AccessDeniedException("Customer identity required");
        }
        UUID userId;
        try { userId = UUID.fromString(principal.getId()); }
        catch (IllegalArgumentException | NullPointerException ex) {
            throw new AccessDeniedException("Customer identity required");
        }
        return customers.findActiveCustomerIdByUserId(userId)
                .orElseThrow(() -> new AccessDeniedException("Customer profile unavailable"));
    }
}
