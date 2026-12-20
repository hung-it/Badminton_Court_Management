package com.bcm.repository;

import com.bcm.entity.InvoiceDetail;
import org.springframework.data.jpa.repository.JpaRepository;

import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Lưu và truy vấn dòng hàng trên hóa đơn để đối soát số tiền và báo cáo sản phẩm.
 */
@Repository
public interface InvoiceDetailRepository extends JpaRepository<InvoiceDetail, UUID> {
    /**
     * Truy vấn các dòng hàng của một hóa đơn.
     */
    List<InvoiceDetail> findByInvoiceId(UUID invoiceId);
    /**
     * Đọc dòng hàng của nhiều hóa đơn trong một lần truy vấn để lập báo cáo.
     */
    List<InvoiceDetail> findByInvoiceIdIn(List<UUID> invoiceIds);
}