package com.bcm.service;

import com.bcm.dto.response.BranchResponse;
import com.bcm.entity.Branch;
import com.bcm.entity.Court;
import com.bcm.entity.CourtStatus;
import com.bcm.exception.ResourceNotFoundException;
import com.bcm.repository.BranchRepository;
import com.bcm.repository.CourtRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Tra cứu cơ sở và sân thuộc cơ sở. Điều phối thay đổi trạng thái hoạt động của cơ sở.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BranchService {
    private final BranchRepository branches;
    private final CourtRepository courts;

    /**
     * Trả danh sách cơ sở đang hoạt động để khách chọn sân.
     */
    public List<BranchResponse> list() {
        var counts = courts.findByDeletedAtIsNullOrderByCourtCodeAsc().stream()
            .filter(c -> c.getBranchId() != null && c.getStatus() == CourtStatus.AVAILABLE && c.getBasePrice().signum() > 0)
            .collect(Collectors.groupingBy(Court::getBranchId, Collectors.counting()));
        return branches.findByActiveTrueAndDeletedAtIsNullOrderByCodeAsc().stream()
            .map(b -> new BranchResponse(b.getId(), b.getCode(), b.getName(), b.getDistrict(), b.getAddress(), b.isActive(), counts.getOrDefault(b.getId(), 0L)))
            .toList();
    }

    /**
     * Trả danh sách cơ sở chưa xóa, gồm cả cơ sở tạm ngừng, cho quản trị.
     */
    public List<BranchResponse> listAll() {
        var counts = courts.findByDeletedAtIsNullOrderByCourtCodeAsc().stream()
            .filter(c -> c.getBranchId() != null && c.getBasePrice().signum() > 0)
            .collect(Collectors.groupingBy(Court::getBranchId, Collectors.counting()));
        return branches.findByDeletedAtIsNullOrderByCodeAsc().stream()
            .map(b -> new BranchResponse(b.getId(), b.getCode(), b.getName(), b.getDistrict(), b.getAddress(), b.isActive(), counts.getOrDefault(b.getId(), 0L)))
            .toList();
    }

    /**
     * Trả các sân thuộc cơ sở được yêu cầu sau khi đối chiếu trạng thái cơ sở.
     */
    public List<Court> courts(UUID branchId) {
        if (!branches.existsByIdAndActiveTrueAndDeletedAtIsNull(branchId)) throw new ResourceNotFoundException("Branch not found");
        return courts.findByBranchIdAndDeletedAtIsNullOrderByBranchCourtNumberAsc(branchId).stream()
            .filter(c -> (c.getStatus() == CourtStatus.AVAILABLE || c.getStatus() == CourtStatus.MAINTENANCE) && c.getBasePrice().signum() > 0).toList();
    }

    /**
     * Cho biết một cơ sở có đang mở để nhận lượt đặt mới.
     */
    public boolean isBranchActive(UUID branchId) {
        if (branchId == null) return false;
        return courts.isBranchActive(branchId);
    }

    /**
     * Đổi trạng thái hoạt động của cơ sở theo thao tác quản trị.
     */
    @Transactional
    public BranchResponse updateStatus(UUID branchId, Boolean active) {
        Branch branch = branches.findByIdAndDeletedAtIsNull(branchId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chi nhánh: " + branchId));
        boolean targetActive = (active != null) ? active : !branch.isActive();
        branch.setActive(targetActive);
        branches.saveAndFlush(branch);
        var counts = courts.findByDeletedAtIsNullOrderByCourtCodeAsc().stream()
                .filter(c -> c.getBranchId() != null && c.getBasePrice().signum() > 0)
                .collect(Collectors.groupingBy(Court::getBranchId, Collectors.counting()));
        return new BranchResponse(branch.getId(), branch.getCode(), branch.getName(), branch.getDistrict(), branch.getAddress(), branch.isActive(), counts.getOrDefault(branch.getId(), 0L));
    }
}
