package com.bcm.repository;

import com.bcm.entity.ImportOrderDetail;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Lưu và truy vấn các dòng hàng của phiếu nhập để kiểm tra tổng tiền và cập nhật tồn kho.
 */
@Repository
public interface ImportOrderDetailRepository extends JpaRepository<ImportOrderDetail, UUID> {

    /**
     * Đọc các dòng hàng thuộc phiếu nhập được yêu cầu.
     */
    List<ImportOrderDetail> findAllByImportOrderId(UUID importOrderId);

    /**
     * Xóa các dòng cũ khi dịch vụ thay nội dung phiếu nhập.
     */
    void deleteAllByImportOrderId(UUID importOrderId);
}