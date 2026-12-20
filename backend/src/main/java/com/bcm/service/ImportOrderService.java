package com.bcm.service;

import com.bcm.dto.request.ImportOrderDetailRequest;
import com.bcm.dto.request.ImportOrderRequest;
import com.bcm.dto.response.ImportOrderResponse;
import com.bcm.entity.ImportOrder;
import com.bcm.entity.ImportOrderDetail;
import com.bcm.entity.Product;
import com.bcm.exception.BadRequestException;
import com.bcm.exception.ResourceNotFoundException;
import com.bcm.repository.ImportOrderDetailRepository;
import com.bcm.repository.ImportOrderRepository;
import com.bcm.repository.ProductRepository;
import com.bcm.repository.SupplierRepository;
import jakarta.persistence.OptimisticLockException;
import lombok.RequiredArgsConstructor;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Quản lý vòng đời phiếu nhập. Đối chiếu mặt hàng và tổng tiền, khóa dữ liệu khi duyệt và cộng tồn kho.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ImportOrderService {

    private static final String DRAFT_STATUS = "DRAFT";
    private static final String RECEIVED_STATUS = "RECEIVED";

    private final ImportOrderRepository importOrderRepository;
    private final ImportOrderDetailRepository detailRepository;
    private final SupplierRepository supplierRepository;
    private final ProductRepository productRepository;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;
    private final com.bcm.security.CurrentStaffService currentStaff;

    /**
     * Lập phiếu nhập từ biểu mẫu thủ công và các dòng hàng đã được đối chiếu.
     */
    @Transactional
    public ImportOrderResponse createManual(com.bcm.dto.request.ManualImportOrderRequest request) {
        currentStaff.requireUserId();
        String supplierName = request.supplierName().strip(),
                productName = request.productName().strip();
        if (supplierName.isBlank() || productName.isBlank())
            throw new BadRequestException("Vui lòng nhập nhà cung cấp và loại sản phẩm");
        // Khóa hàng danh mục để tra cứu hoặc tạo tên tuần tự giữa các lần nhập hàng độc lập.
        var categories =
                jdbc.queryForList(
                        "SELECT id FROM categories WHERE lower(category_name)=lower(?) AND deleted_at IS NULL ORDER BY id",
                        UUID.class,
                        "Hàng nhập kho");
        UUID categoryId =
                categories.isEmpty()
                        ? UUID.nameUUIDFromBytes(
                                "bcm:manual-import-category"
                                        .getBytes(java.nio.charset.StandardCharsets.UTF_8))
                        : categories.get(0);
        if (categories.isEmpty())
            jdbc.update(
                    "INSERT INTO categories(id,category_name) VALUES (?,?) ON CONFLICT (id) DO NOTHING",
                    categoryId,
                    "Hàng nhập kho");
        if (jdbc.queryForList(
                        "SELECT id FROM categories WHERE id=? AND deleted_at IS NULL FOR UPDATE",
                        UUID.class,
                        categoryId)
                .isEmpty())
            throw new BadRequestException(
                    "Danh mục Hàng nhập kho đã bị xóa; cần khôi phục danh mục trước khi nhập");
        var suppliers =
                jdbc.queryForList(
                        "SELECT id FROM suppliers WHERE lower(btrim(name))=lower(?) AND deleted_at IS NULL",
                        UUID.class,
                        supplierName);
        if (suppliers.size() > 1)
            throw new com.bcm.exception.DuplicateResourceException(
                    "Có nhiều nhà cung cấp trùng tên; vui lòng nhập tên phân biệt");
        UUID supplierId =
                suppliers.isEmpty()
                        ? supplierRepository
                                .saveAndFlush(
                                        com.bcm.entity.Supplier.builder()
                                                .name(supplierName)
                                                .build())
                                .getId()
                        : suppliers.get(0);
        var products =
                jdbc.queryForList(
                        "SELECT id FROM products WHERE lower(btrim(name))=lower(?) AND type='GOODS' AND deleted_at IS NULL",
                        UUID.class,
                        productName);
        if (products.size() > 1)
            throw new com.bcm.exception.DuplicateResourceException(
                    "Có nhiều sản phẩm trùng tên; vui lòng nhập tên phân biệt");
        UUID productId;
        if (products.isEmpty()) {
            Product product = new Product();
            product.setName(productName);
            product.setCategoryId(categoryId);
            product.setType(com.bcm.entity.ProductType.GOODS);
            product.setUnit("cái");
            product.setPrice(BigDecimal.ZERO);
            product.setStockQuantity(0);
            productId = productRepository.saveAndFlush(product).getId();
        } else productId = products.get(0);
        long cents = request.totalAmount().movePointRight(2).longValueExact();
        int quantity = request.quantity(), remainder = (int) (cents % quantity);
        long unit = cents / quantity;
        var lines = new java.util.ArrayList<ImportOrderDetailRequest>();
        if (quantity > remainder)
            lines.add(
                    new ImportOrderDetailRequest(
                            productId, quantity - remainder, BigDecimal.valueOf(unit, 2)));
        if (remainder > 0)
            lines.add(
                    new ImportOrderDetailRequest(
                            productId, remainder, BigDecimal.valueOf(unit + 1, 2)));
        return create(
                new ImportOrderRequest(
                        supplierId,
                        java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")),
                        null,
                        lines));
    }

    /**
     * Đọc danh sách phiếu nhập hợp lệ để hiển thị trong quản trị kho.
     */
    public List<ImportOrderResponse> findAll() {
        return importOrderRepository.findAllByDeletedAtIsNullOrderByImportDateDesc().stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Đọc chi tiết một phiếu nhập cùng các mặt hàng nhập.
     */
    public ImportOrderResponse findById(UUID id) {
        return toResponse(getOrder(id));
    }

    /**
     * Tạo phiếu nhập với nhà cung cấp, các dòng hàng và tổng chi phí do backend tính.
     */
    @Transactional
    public ImportOrderResponse create(ImportOrderRequest request) {
        UUID actor = currentStaff.requireUserId();
        requireProducts(request.getDetails());
        requireSupplier(request.getSupplierId());
        ImportOrder order =
                ImportOrder.builder()
                        .supplierId(request.getSupplierId())
                        .status(DRAFT_STATUS)
                        .totalAmount(calculateTotal(request.getDetails()))
                        .importDate(request.getImportDate())
                        .createdBy(currentStaff.currentStaffId().orElse(null))
                        .createdByUser(actor)
                        .updatedBy(currentStaff.currentStaffId().orElse(null))
                        .updatedByUser(actor)
                        .build();
        ImportOrder savedOrder = importOrderRepository.saveAndFlush(order);
        saveDetails(savedOrder.getId(), request.getDetails());
        return toResponse(savedOrder);
    }

    /**
     * Sửa nội dung phiếu nhập còn được phép chỉnh sửa và tính lại tổng tiền.
     */
    @Transactional
    public ImportOrderResponse update(UUID id, ImportOrderRequest request) {
        UUID actor = currentStaff.requireUserId();
        requireProducts(request.getDetails());
        requireSupplier(request.getSupplierId());
        ImportOrder order =
                importOrderRepository
                        .findForUpdate(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Import order not found"));
        ensureEditable(order);
        order.setSupplierId(request.getSupplierId());
        order.setImportDate(request.getImportDate());
        order.setTotalAmount(calculateTotal(request.getDetails()));
        order.setUpdatedBy(currentStaff.currentStaffId().orElse(null));
        order.setUpdatedByUser(actor);
        ImportOrder savedOrder = importOrderRepository.saveAndFlush(order);
        detailRepository.deleteAllByImportOrderId(id);
        saveDetails(savedOrder.getId(), request.getDetails());
        return toResponse(savedOrder);
    }

    /**
     * Xóa mềm phiếu nhập theo điều kiện chỉnh sửa và trạng thái phiếu.
     */
    @Transactional
    public void delete(UUID id) {
        UUID actor = currentStaff.requireUserId();
        ImportOrder order =
                importOrderRepository
                        .findForUpdate(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Import order not found"));
        ensureEditable(order);
        order.setStatus("CANCELLED");
        order.setUpdatedBy(currentStaff.currentStaffId().orElse(null));
        order.setUpdatedByUser(actor);
        importOrderRepository.save(order);
    }

    /**
     * Khóa phiếu nhập và hàng liên quan, xác nhận đã nhận hàng rồi cập nhật số lượng tồn.
     */
    @Transactional
    public ImportOrderResponse approve(UUID id) {
        UUID actor = currentStaff.requireUserId();
        ImportOrder order =
                importOrderRepository
                        .findForUpdate(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Import order not found"));
        ensureEditable(order);
        List<ImportOrderDetail> details = detailRepository.findAllByImportOrderId(id);
        if (details.isEmpty()) {
            throw new BadRequestException("Phiếu nhập phải có ít nhất một sản phẩm");
        }

        try {
            for (ImportOrderDetail detail :
                    details.stream()
                            .sorted(java.util.Comparator.comparing(ImportOrderDetail::getProductId))
                            .toList()) {
                Product product =
                        productRepository
                                .findByIdForPriceApproval(detail.getProductId())
                                .orElseThrow(
                                        () ->
                                                new ResourceNotFoundException(
                                                        "Product", "id", detail.getProductId()));
                if (product.getDeletedAt() != null
                        || product.getType() != com.bcm.entity.ProductType.GOODS)
                    throw new BadRequestException("Chỉ nhận hàng GOODS đang hoạt động, chưa xóa.");
                int currentStock =
                        product.getStockQuantity() == null ? 0 : product.getStockQuantity();
                product.setStockQuantity(Math.addExact(currentStock, detail.getQuantity()));
                productRepository.saveAndFlush(product);
            }
        } catch (ObjectOptimisticLockingFailureException
                | OptimisticLockException
                | ArithmeticException exception) {
            throw new BadRequestException(
                    "Tồn kho vừa được cập nhật bởi giao dịch khác, vui lòng thử lại");
        }

        order.setStatus(RECEIVED_STATUS);
        order.setUpdatedBy(currentStaff.currentStaffId().orElse(null));
        order.setUpdatedByUser(actor);
        ImportOrder savedOrder = importOrderRepository.saveAndFlush(order);
        return toResponse(savedOrder);
    }

    /**
     * Tìm phiếu nhập cần xử lý và báo lỗi nếu phiếu không còn khả dụng.
     */
    private ImportOrder getOrder(UUID id) {
        return importOrderRepository
                .findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Import order", "id", id));
    }

    /**
     * Xác minh nhà cung cấp được chọn tồn tại và có thể sử dụng cho phiếu nhập.
     */
    private void requireSupplier(UUID supplierId) {
        supplierRepository
                .findById(supplierId)
                .filter(supplier -> supplier.getDeletedAt() == null)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier", "id", supplierId));
    }

    /**
     * Kiểm tra trạng thái phiếu trước khi cho sửa hoặc xóa.
     */
    private void ensureEditable(ImportOrder order) {
        if (RECEIVED_STATUS.equals(order.getStatus()))
            throw new BadRequestException("Phiếu đã được nhận hàng");
        if (!DRAFT_STATUS.equals(order.getStatus())) {
            throw new BadRequestException("Phiếu nhập không ở trạng thái có thể thay đổi");
        }
    }

    /**
     * Xác minh các mã mặt hàng trên phiếu nhập và chuẩn bị dữ liệu sản phẩm để tính hoặc cập nhật tồn.
     */
    private void requireProducts(List<ImportOrderDetailRequest> details) {
        for (var detail : details) {
            var p =
                    productRepository
                            .findByIdAndDeletedAtIsNull(detail.getProductId())
                            .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
            if (p.getType() != com.bcm.entity.ProductType.GOODS)
                throw new BadRequestException("Chỉ nhập kho sản phẩm GOODS đang hoạt động.");
            if (detail.getQuantity() == null
                    || detail.getQuantity() <= 0
                    || detail.getImportPrice() == null
                    || detail.getImportPrice().signum() < 0)
                throw new BadRequestException("Số lượng/giá nhập không hợp lệ");
        }
    }

    /**
     * Cộng số lượng nhân đơn giá nhập để tính tổng chi phí của phiếu.
     */
    private BigDecimal calculateTotal(List<ImportOrderDetailRequest> details) {
        return details.stream()
                .map(
                        detail ->
                                detail.getImportPrice()
                                        .multiply(BigDecimal.valueOf(detail.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * Lưu các dòng mặt hàng thuộc phiếu nhập đã tạo hoặc cập nhật.
     */
    private void saveDetails(UUID orderId, List<ImportOrderDetailRequest> detailRequests) {
        List<ImportOrderDetail> details =
                detailRequests.stream()
                        .map(
                                detail ->
                                        ImportOrderDetail.builder()
                                                .importOrderId(orderId)
                                                .productId(detail.getProductId())
                                                .quantity(detail.getQuantity())
                                                .importPrice(detail.getImportPrice())
                                                .build())
                        .toList();
        detailRepository.saveAll(details);
    }

    /**
     * Chuyển đầu phiếu và các dòng hàng thành dữ liệu trả cho giao diện.
     */
    private ImportOrderResponse toResponse(ImportOrder order) {
        return ImportOrderResponse.from(
                order, detailRepository.findAllByImportOrderId(order.getId()));
    }
}
