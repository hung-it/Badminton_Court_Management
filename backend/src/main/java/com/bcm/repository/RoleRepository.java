package com.bcm.repository;

import com.bcm.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * Repository của thực thể Role.
 */
@Repository
public interface RoleRepository extends JpaRepository<Role, UUID> {

    /**
     * Tìm vai trò theo tên.
     * @param roleName Tên vai trò (ADMIN, STAFF, CUSTOMER)
     * @return Optional chứa vai trò nếu tìm thấy
     */
    Optional<Role> findByRoleName(String roleName);

    /**
     * Kiểm tra vai trò có tồn tại theo tên.
     * @param roleName Tên vai trò
     * @return true nếu vai trò tồn tại
     */
    Boolean existsByRoleName(String roleName);
}
