package com.bcm.security;

import com.bcm.entity.User;
import com.bcm.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Triển khai UserDetailsService riêng cho Spring Security.
 * Đọc người dùng từ cơ sở dữ liệu và chuyển thành UserDetails.
 */
@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    /**
     * Nạp người dùng theo email, dùng email làm username trong Spring Security.
     * @param email Email của người dùng
     * @return UserDetails dùng để xác thực
     * @throws UsernameNotFoundException Nếu không tìm thấy người dùng
     */
    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        String normalized = CredentialPolicy.email(email);
        User user = userRepository.findByEmail(normalized)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        boolean locked = user.getDeletedAt() != null;
        return UserPrincipal.create(user, !locked);
    }
}
