package com.bcm.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * BaseEntity - Lớp cơ sở trừu tượng của các thực thể
 *
 * Cung cấp các trường dùng chung
 * - id (UUID): Khóa chính
 * - created_at: Thời điểm tạo, được điền tự động
 * - updated_at: Thời điểm cập nhật cuối, được điền tự động
 * - deleted_at: Thời điểm xóa mềm
 *
 * Cách dùng
 * public class User extends BaseEntity {
 *     // Các trường bổ sung...
 * }
 */
@Getter
@Setter
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class BaseEntity {

    /**
     * Khóa chính kiểu UUID.
     * Tự sinh khi tạo thực thể mới.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    /**
     * Thời điểm tạo.
     * Tự điền khi lưu thực thể lần đầu.
     */
    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /**
     * Thời điểm cập nhật cuối.
     * Tự điền khi thực thể thay đổi.
     */
    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    /**
     * Thời điểm xóa mềm.
     * null là chưa xóa.
     * Khác null là đã xóa.
     */
    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    /**
     * Callback vòng đời chạy trước khi lưu lần đầu.
     * Bảo đảm created_at và updated_at có giá trị.
     */
    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
    }

    /**
     * Callback vòng đời chạy trước khi cập nhật.
     * Tự cập nhật updated_at.
     */
    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Xóa mềm bằng cách đánh dấu thực thể là đã xóa.
     * Bản ghi vẫn được giữ trong cơ sở dữ liệu.
     */
    public void softDelete() {
        this.deletedAt = LocalDateTime.now();
    }

    /**
     * Kiểm tra thực thể đã bị xóa mềm chưa.
     */
    public boolean isDeleted() {
        return this.deletedAt != null;
    }

    /**
     * Khôi phục thực thể đã xóa mềm.
     */
    public void restore() {
        this.deletedAt = null;
    }
}
