package com.bcm.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.HashSet;
import java.util.Set;

/**
 * Thực thể User phục vụ xác thực và quản lý người dùng.
 * Ánh xạ đến bảng users trong cơ sở dữ liệu.
 */
@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User extends BaseEntity {

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    /**
     * Mật khẩu đã băm để đối chiếu đăng nhập, lưu riêng ở phía backend.
     */
    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "full_name", nullable = false, length = 255)
    private String fullName;

    @Column(nullable = false, length = 20)
    private String phone;

    @Column(columnDefinition = "TEXT")
    private String address;

    // Mốc thu hồi token độc lập với các mốc cập nhật hồ sơ và nhật ký thông thường.
    // Chỉ service quản lý vòng đời tài khoản cập nhật mốc này bằng SQL sau khi khóa hàng.
    /**
     * Mốc phiên bản xác thực. Thay đổi mốc này làm JWT cũ không còn khớp khi xác thực.
     */
    @Column(name = "token_version", nullable = false, updatable = false)
    @org.hibernate.annotations.ColumnDefault("0")
    @Builder.Default
    private Long tokenVersion = 0L;

    /**
     * Tập vai trò liên kết với tài khoản để Spring Security áp dụng quyền.
     */
    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
        name = "user_roles",
        joinColumns = @JoinColumn(name = "user_id"),
        inverseJoinColumns = @JoinColumn(name = "role_id")
    )
    @Builder.Default
    private Set<Role> roles = new HashSet<>();

    // Các phương thức hỗ trợ.
    /**
     * Thêm quyền vào tập vai trò gắn với tài khoản.
     */
    public void addRole(Role role) {
        this.roles.add(role);
        role.getUsers().add(this);
    }

    /**
     * Loại quyền khỏi tập vai trò gắn với tài khoản.
     */
    public void removeRole(Role role) {
        this.roles.remove(role);
        role.getUsers().remove(this);
    }

    /**
     * Kiểm tra tài khoản đã được gán vai trò được yêu cầu hay chưa.
     */
    public boolean hasRole(String roleName) {
        return roles.stream()
                .anyMatch(role -> role.getRoleName().equalsIgnoreCase(roleName));
    }
}
