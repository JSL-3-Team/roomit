package com.roomit.roomit.branch.repository;

import com.roomit.roomit.branch.domain.BranchHoliday;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BranchHolidayRepository extends JpaRepository<BranchHoliday, Long> {
    List<BranchHoliday> findAllByBranch_IdAndHolidayDateBetweenOrderByHolidayDate(
            Long branchId, LocalDate from, LocalDate to);

    Optional<BranchHoliday> findByIdAndBranch_Id(Long id, Long branchId);

    boolean existsByBranch_IdAndHolidayDate(Long branchId, LocalDate holidayDate);
}
