package com.bcm.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Ánh xạ đầu phiếu nhập, gồm nhà cung cấp, ngày nhập, trạng thái duyệt và tổng chi phí nhập.
 */
@Entity
@Table(name = "import_orders")
@EntityListeners(AuditingEntityListener.class)
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImportOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    /**
     * Nhà cung cấp gắn với phiếu nhập.
     */
    @Column(name = "supplier_id", nullable = false)
    private UUID supplierId;

    /**
     * Trạng thái xử lý phiếu. Tổng hợp chi phí nhập chỉ xét phiếu đã nhận theo bộ lọc thống kê.
     */
    @Column(nullable = false, length = 20)
    private String status;

    /**
     * Tổng chi phí nhập, được tính từ số lượng và giá nhập từng dòng.
     */
    @Column(name = "total_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount;

    /**
     * Ngày nghiệp vụ của phiếu dùng để nhóm chi phí nhập theo kỳ.
     */
    @Column(name = "import_date", nullable = false)
    private LocalDate importDate;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "updated_by")
    private UUID updatedBy;
    /**
     * Mã tài khoản thực hiện thao tác tạo phiếu để phục vụ kiểm toán.
     */
    private UUID createdByUser;
    /**
     * Mã tài khoản thực hiện lần cập nhật được ghi nhận.
     */
    private UUID updatedByUser;
}