package com.bcm.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Định danh và hồ sơ khách hàng. ID người dùng và ID khách hàng là hai giá trị riêng. */
@Entity
@Table(name = "customers")
@Getter
@Setter
public class Customer extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "user_id", nullable = true, unique = true)
    private User user;
    @Column(name = "full_name", nullable = false)
    private String fullName;
    @Column(name = "phone", nullable = false, length = 20)
    private String phone;
    @Column(name = "address", columnDefinition = "text")
    private String address;
}
