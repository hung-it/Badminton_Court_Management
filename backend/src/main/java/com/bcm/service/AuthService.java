package com.bcm.service;

import com.bcm.dto.request.LoginRequest;
import com.bcm.dto.request.RefreshTokenRequest;
import com.bcm.dto.request.RegisterRequest;
import com.bcm.dto.response.LoginResponse;
import com.bcm.dto.response.UserResponse;
import com.bcm.entity.Role;
import com.bcm.entity.User;
import com.bcm.entity.Customer;
import com.bcm.repository.CustomerRepository;
import com.bcm.exception.BadRequestException;
import com.bcm.exception.DuplicateResourceException;
import com.bcm.exception.ResourceNotFoundException;
import com.bcm.security.UserPrincipal;
import com.bcm.repository.RoleRepository;
import com.bcm.repository.UserRepository;
import com.bcm.util.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * Service xử lý xác thực.
 * - Đăng ký tài khoản.
 * - Đăng nhập.
 * - Làm mới token.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final AuthenticationManager authenticationManager;

    /**
     * Đăng ký tài khoản mới với vai trò CUSTOMER mặc định.
     * @param request Thông tin đăng ký
     * @return Phản hồi đăng nhập kèm token
     */
    @Transactional
    public LoginResponse register(RegisterRequest request) {
        request.setEmail(com.bcm.security.CredentialPolicy.email(request.getEmail()));
        if ("0000000000".equals(request.getPhone())
                || "guest@bcm.com".equalsIgnoreCase(request.getEmail().strip())) {
            throw new BadRequestException("Reserved POS guest identity");
        }
        // Kiểm tra email đã tồn tại chưa.
        com.bcm.security.CredentialPolicy.requireNewPassword(request.getPassword());
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new DuplicateResourceException("Email already registered");
        }

        // Lấy vai trò CUSTOMER.
        Role customerRole = roleRepository.findByRoleName("CUSTOMER")
                .orElseThrow(() -> new RuntimeException("CUSTOMER role not found. Please run data seeder."));

        // Tạo tài khoản mới.
        User user = User.builder()
                .email(request.getEmail())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .fullName(request.getFullName())
                .phone(request.getPhone())
                .address(request.getAddress())
                .roles(Set.of(customerRole))
                .build();

        User savedUser = userRepository.saveAndFlush(user);
        Customer customer = new Customer();
        customer.setUser(savedUser);
        customer.setFullName(request.getFullName());
        customer.setPhone(request.getPhone());
        customer.setAddress(request.getAddress());
        customerRepository.saveAndFlush(customer);
        log.info("New user registered: {}", savedUser.getEmail());

        // Sinh token.
        UserPrincipal principal = UserPrincipal.create(savedUser);
        String accessToken = jwtUtil.generateAccessToken(principal);
        String refreshToken = jwtUtil.generateRefreshToken(principal);

        UserResponse userResponse = UserResponse.fromEntity(savedUser);

        return new LoginResponse(accessToken, refreshToken, userResponse);
    }

    /**
     * Xác thực người dùng và sinh token.
     * @param request Thông tin đăng nhập
     * @return Phản hồi đăng nhập kèm token
     */
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        request.setEmail(com.bcm.security.CredentialPolicy.email(request.getEmail()));
        // Xác thực người dùng.
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword())
        );

        UserDetails userDetails = (UserDetails) authentication.getPrincipal();

        // Đọc người dùng từ cơ sở dữ liệu.
        User user = userRepository.findByEmailAndDeletedAtIsNull(request.getEmail())
                .orElseGet(() -> {
                    userRepository.findByEmail(request.getEmail()).ifPresent(u -> {
                        if (u.getDeletedAt() != null) {
                            throw new org.springframework.security.authentication.LockedException("User account is locked");
                        }
                    });
                    throw new ResourceNotFoundException("User not found");
                });

        // Sinh token.
        UserPrincipal principal = authentication.getPrincipal() instanceof UserPrincipal p
                ? p : UserPrincipal.create(user);
        String accessToken = jwtUtil.generateAccessToken(principal);
        String refreshToken = jwtUtil.generateRefreshToken(principal);

        UserResponse userResponse = UserResponse.fromEntity(user);

        log.info("User logged in: {}", user.getEmail());

        return new LoginResponse(accessToken, refreshToken, userResponse);
    }

    /**
     * Dùng refresh token để cấp access token mới.
     * @param request Yêu cầu chứa refresh token
     * @return Phản hồi đăng nhập kèm token mới
     */
    @Transactional(readOnly = true)
    public LoginResponse refreshToken(RefreshTokenRequest request) {
        String refreshToken = request.getRefreshToken();

        // Xác minh refresh token.
        if (!jwtUtil.validateToken(refreshToken) || !jwtUtil.isRefreshToken(refreshToken)) {
            throw new org.springframework.security.authentication.BadCredentialsException("Invalid or expired refresh token");
        }

        java.util.UUID userId;
        try {
            userId = java.util.UUID.fromString(jwtUtil.extractUserId(refreshToken));
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new org.springframework.security.authentication.BadCredentialsException("Refresh identity required");
        }
        User user = userRepository.findById(userId).filter(u -> u.getDeletedAt() == null)
                .orElseThrow(() -> new org.springframework.security.authentication.BadCredentialsException("Account unavailable"));

        // Sinh token mới.
        UserPrincipal principal = UserPrincipal.create(user);
        if (!jwtUtil.validateToken(refreshToken, principal)) {
            throw new org.springframework.security.authentication.BadCredentialsException("Invalid or revoked refresh token");
        }
        String newAccessToken = jwtUtil.generateAccessToken(principal);
        String newRefreshToken = jwtUtil.generateRefreshToken(principal);

        UserResponse userResponse = UserResponse.fromEntity(user);

        log.info("Token refreshed for user: {}", user.getEmail());

        return new LoginResponse(newAccessToken, newRefreshToken, userResponse);
    }
}
