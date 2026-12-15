package com.roomit.roomit.branch.repository;

import com.roomit.roomit.branch.domain.BranchOperatingHour;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BranchOperatingHourDataAccess extends JpaRepository<BranchOperatingHour, Long> {
    List<BranchOperatingHour> findAllByBranch_IdOrderByDayOfWeek(Long branchId);

    Optional<BranchOperatingHour> findByBranch_IdAndDayOfWeek(Long branchId, short dayOfWeek);
}