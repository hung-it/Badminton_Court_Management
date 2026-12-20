package com.bcm.repository;

import com.bcm.entity.ImportOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Truy vấn đầu phiếu nhập, lấy khóa khi duyệt và tính chi phí đã nhập theo kỳ.
 */
@Repository
public interface ImportOrderRepository extends JpaRepository<ImportOrder, UUID> {
    /**
     * Khóa phiếu nhập trước khi sửa hoặc duyệt để tránh nhập kho hai lần.
     */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select o from ImportOrder o where o.id=:id")
    Optional<ImportOrder> findForUpdate(@org.springframework.data.repository.query.Param("id") UUID id);


    /**
     * Cộng giá trị phiếu nhập đã nhận trong khoảng ngày nhập để tính chi phí.
     */
    @org.springframework.data.jpa.repository.Query("select coalesce(sum(o.totalAmount),0) from ImportOrder o where o.status = 'RECEIVED' and o.importDate >= :from and o.importDate < :to")
    java.math.BigDecimal sumExpense(@org.springframework.data.repository.query.Param("from") java.time.LocalDate from,
                                   @org.springframework.data.repository.query.Param("to") java.time.LocalDate to);

    /**
     * Lấy danh sách phiếu trừ trạng thái chỉ định, phiếu mới đứng trước.
     */
    List<ImportOrder> findAllByStatusNotOrderByImportDateDesc(String status);

    /**
     * Lấy danh sách phiếu, sắp theo ngày nhập giảm dần.
     */
    List<ImportOrder> findAllByOrderByImportDateDesc();

    /**
     * Lấy phiếu chưa xóa, ưu tiên phiếu có ngày nhập gần đây.
     */
    default List<ImportOrder> findAllByDeletedAtIsNullOrderByImportDateDesc() {
        return findAllByStatusNotOrderByImportDateDesc("CANCELLED");
    }

    /**
     * Tìm phiếu theo mã với điều kiện loại một trạng thái.
     */
    Optional<ImportOrder> findByIdAndStatusNot(UUID id, String status);

    /**
     * Tìm phiếu nhập theo khóa chính, loại các bản ghi đã xóa mềm.
     */
    default Optional<ImportOrder> findByIdAndDeletedAtIsNull(UUID id) {
        return findByIdAndStatusNot(id, "CANCELLED");
    }
}
