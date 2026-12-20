package com.bcm.security;

import com.bcm.entity.User;
import lombok.AllArgsConstructor;
import lombok.Data;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.stream.Collectors;

/**
 * Triển khai UserDetails của Spring Security.
 * Bọc thực thể User để xác thực và phân quyền.
 */
@Data
@AllArgsConstructor
public class UserPrincipal implements UserDetails {

    private String id;
    private String email;
    private String password;
    private Collection<? extends GrantedAuthority> authorities;
    private boolean enabled;
    private Long tokenVersion;

    /**
     * Nhận các thành phần phụ thuộc và cấu hình dùng cho nghiệp vụ của lớp.
     */
    public UserPrincipal(String id, String email, String password,
                         Collection<? extends GrantedAuthority> authorities, boolean enabled) {
        this(id, email, password, authorities, enabled, 0L);
    }

    /**
     * Tạo UserPrincipal từ thực thể User.
     */
    public static UserPrincipal create(User user) {
        return create(user, user.getDeletedAt() == null);
    }

    /**
     * Chuyển thông tin tài khoản, quyền và trạng thái hoạt động sang danh tính dùng trong Spring Security.
     */
    public static UserPrincipal create(User user, boolean enabled) {
        Collection<GrantedAuthority> authorities = user.getRoles().stream()
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role.getRoleName()))
                .collect(Collectors.toList());

        return new UserPrincipal(
                user.getId().toString(),
                user.getEmail(),
                user.getPasswordHash(),
                authorities,
                enabled,
                user.getTokenVersion()
        );
    }

    /**
     * Trả tập quyền theo định dạng mà Spring Security dùng khi duyệt truy cập.
     */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    /**
     * Trả mật khẩu đã băm để bộ xác thực có thể đối chiếu.
     */
    @Override
    public String getPassword() {
        return password;
    }

    /**
     * Trả email làm tên đăng nhập theo hợp đồng UserDetails.
     */
    @Override
    public String getUsername() {
        return email; // Dùng email làm username.
    }

    /**
     * Cung cấp trạng thái hết hạn tài khoản cho Spring Security.
     */
    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    /**
     * Cung cấp trạng thái khóa tài khoản cho Spring Security.
     */
    @Override
    public boolean isAccountNonLocked() {
        return enabled;
    }

    /**
     * Cung cấp trạng thái hết hạn thông tin xác thực theo hợp đồng UserDetails.
     */
    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    /**
     * Cho biết danh tính có được phép xác thực theo trạng thái kích hoạt hiện tại.
     */
    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
