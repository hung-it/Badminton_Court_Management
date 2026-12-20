package com.bcm.service;

import com.bcm.dto.request.SupplierRequest;
import com.bcm.entity.Supplier;
import com.bcm.exception.ResourceNotFoundException;
import com.bcm.repository.SupplierRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Tổ chức CRUD nhà cung cấp và kiểm tra điều kiện xóa khi dữ liệu đã được sử dụng trong phiếu nhập.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SupplierService {

    private final SupplierRepository supplierRepository;

    /**
     * Đọc danh sách nhà cung cấp còn sử dụng.
     */
    public List<Supplier> findAll() {
        return supplierRepository.findAllByDeletedAtIsNullOrderByNameAsc();
    }

    /**
     * Tìm chi tiết nhà cung cấp theo mã lưu trữ.
     */
    public Supplier findById(UUID id) {
        return supplierRepository.findById(id)
                .filter(supplier -> supplier.getDeletedAt() == null)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier", "id", id));
    }

    /**
     * Lưu nhà cung cấp mới từ dữ liệu đã kiểm tra.
     */
    @Transactional
    public Supplier create(SupplierRequest request) {
        Supplier supplier = Supplier.builder()
                .name(request.getName().trim())
                .phone(request.getPhone())
                .address(request.getAddress())
                .build();
        return supplierRepository.save(supplier);
    }

    /**
     * Cập nhật thông tin nhà cung cấp hiện có.
     */
    @Transactional
    public Supplier update(UUID id, SupplierRequest request) {
        Supplier supplier = findById(id);
        supplier.setName(request.getName().trim());
        supplier.setPhone(request.getPhone());
        supplier.setAddress(request.getAddress());
        return supplierRepository.save(supplier);
    }

    /**
     * Xóa mềm nhà cung cấp nếu dữ liệu liên quan cho phép.
     */
    @Transactional
    public void delete(UUID id) {
        Supplier supplier = findById(id);
        supplier.softDelete();
        supplierRepository.save(supplier);
    }
}