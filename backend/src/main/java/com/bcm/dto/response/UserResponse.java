package com.bcm.dto.response;

import com.bcm.entity.User;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * DTO chứa thông tin người dùng trong phản hồi.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserResponse {

    private String id;
    private String email;
    private String fullName;
    private String phone;
    private String address;
    private Set<String> roles;
    private Boolean canEditProfile;

    /**
     * Chuyển thực thể User thành DTO UserResponse.
     * @param user Thực thể User
     * @return DTO UserResponse
     */
    public static UserResponse fromEntity(User user) {
        return UserResponse.builder()
                .id(user.getId().toString())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .phone(user.getPhone())
                .address(user.getAddress())
                .roles(user.getRoles().stream()
                        .map(role -> role.getRoleName())
                        .collect(Collectors.toSet()))
                .build();
    }
}
