package com.roomit.roomit.branch.repository;

import com.roomit.roomit.branch.domain.BranchImage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BranchImageRepository extends JpaRepository<BranchImage, Long> {
    List<BranchImage> findByBranchIdInOrderBySortOrderAscIdAsc(Collection<Long> branchIds);
    List<BranchImage> findByBranchIdOrderBySortOrderAscIdAsc(Long branchId);
    Optional<BranchImage> findByIdAndBranchId(Long id, Long branchId);
}
