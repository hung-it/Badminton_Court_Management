package com.bcm.repository;

import com.bcm.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * Repository của thực thể User.
 */
@Repository
public interface UserRepository extends JpaRepository<User, UUID> {
    /**
     * Tìm và khóa tài khoản đang hoạt động cho thao tác cập nhật xác thực.
     */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select u from User u where u.id=:id and u.deletedAt is null")
    Optional<User> findActiveForUpdate(@org.springframework.data.repository.query.Param("id") UUID id);

    /**
     * Tìm người dùng theo email.
     * @param email Email của người dùng
     * @return Optional chứa người dùng nếu tìm thấy
     */
    Optional<User> findByEmail(String email);

    /**
     * Kiểm tra email đã tồn tại chưa.
     * @param email Email cần kiểm tra
     * @return true nếu email đã tồn tại
     */
    Boolean existsByEmail(String email);

    /**
     * Tìm người dùng chưa bị xóa mềm theo email.
     * @param email Email của người dùng
     * @return Optional chứa người dùng nếu tìm thấy
     */
    Optional<User> findByEmailAndDeletedAtIsNull(String email);
}
