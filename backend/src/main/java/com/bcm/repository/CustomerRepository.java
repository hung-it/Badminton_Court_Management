package com.bcm.repository;

import com.bcm.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Tìm hồ sơ khách theo tài khoản, điện thoại hoặc mã hồ sơ. Cung cấp truy vấn có khóa cho thao tác đồng thời.
 */
public interface CustomerRepository extends JpaRepository<Customer, UUID> {
    /**
     * Khóa hồ sơ khách đang hoạt động theo mã tài khoản để cập nhật an toàn.
     */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Customer c where c.user.id=:userId and c.deletedAt is null")
    Optional<Customer> findActiveForUpdateByUserId(@Param("userId") UUID userId);
    /**
     * Chỉ lấy mã hồ sơ khách còn hoạt động gắn với tài khoản.
     */
    @Query("select c.id from Customer c where c.user.id = :userId and c.deletedAt is null")
    Optional<UUID> findActiveCustomerIdByUserId(@Param("userId") UUID userId);

    /**
     * Tìm hồ sơ khách có số điện thoại được cung cấp.
     */
    Optional<Customer> findByPhone(String phone);

    /**
     * Lấy danh sách hồ sơ khách chưa xóa, sắp tăng dần theo tên khách.
     */
    List<Customer> findAllByDeletedAtIsNullOrderByFullNameAsc();
}
