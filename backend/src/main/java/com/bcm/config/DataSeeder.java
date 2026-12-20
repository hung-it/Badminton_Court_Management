package com.bcm.config;

import com.bcm.entity.Role;
import com.bcm.entity.User;
import com.bcm.repository.RoleRepository;
import com.bcm.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

/**
 * Khởi tạo dữ liệu mặc định gồm vai trò, tài khoản quản trị và khách vãng lai.
 * Tự chạy khi ứng dụng khởi động.
 */
@Component
@org.springframework.core.annotation.Order(0)
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name="bcm.seed.enabled", havingValue="true", matchIfMissing=true)
@RequiredArgsConstructor
@Slf4j
public class DataSeeder implements CommandLineRunner {

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;

    /**
     * Chạy các bước seed mặc định khi ứng dụng khởi động với cấu hình cho phép.
     */
    @Override
    @Transactional
    public void run(String... args) {
        seedRoles();
        seedAdminUser();
    }

    /**
     * Khởi tạo các vai trò mặc định ADMIN, STAFF và CUSTOMER.
     */
    private void seedRoles() {
        if (roleRepository.count() == 0) {
            log.info("Seeding roles...");

            Role adminRole = Role.builder()
                    .roleName("ADMIN")
                    .build();

            Role staffRole = Role.builder()
                    .roleName("STAFF")
                    .build();

            Role customerRole = Role.builder()
                    .roleName("CUSTOMER")
                    .build();

            roleRepository.save(adminRole);
            roleRepository.save(staffRole);
            roleRepository.save(customerRole);

            log.info("✅ Roles seeded: ADMIN, STAFF, CUSTOMER");
        } else {
            log.info("Roles already exist, skipping seeding");
        }
    }

    /**
     * Khởi tạo tài khoản quản trị mặc định.
     * Email: admin@bcm.com
     * Mật khẩu: admin123
     */
    private void seedAdminUser() {
        String adminEmail = "admin@bcm.com";

        if (!userRepository.existsByEmail(adminEmail)) {
            log.info("Seeding admin user...");

            Role adminRole = roleRepository.findByRoleName("ADMIN")
                    .orElseThrow(() -> new RuntimeException("ADMIN role not found"));

            User admin = User.builder()
                    .email(adminEmail)
                    .passwordHash(passwordEncoder.encode("admin123"))
                    .fullName("System Administrator")
                    .phone("0000000000")
                    .address("System")
                    .roles(Set.of(adminRole))
                    .build();

            userRepository.save(admin);

            log.info("✅ Admin user seeded:");
            log.info("   Email: admin@bcm.com");
            log.info("   Password: admin123");
            log.info("   ⚠️  IMPORTANT: Change this password in production!");
        } else {
            log.info("Admin user already exists, skipping seeding");
        }
    }

}
