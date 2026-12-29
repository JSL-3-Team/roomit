package com.roomit.roomit.branch.service;

import com.roomit.roomit.branch.controller.dto.BranchHolidayCreateRequest;
import com.roomit.roomit.branch.controller.dto.BranchHolidayInfo;
import com.roomit.roomit.branch.domain.Branch;
import com.roomit.roomit.branch.domain.BranchHoliday;
import com.roomit.roomit.branch.exception.BranchErrorCode;
import com.roomit.roomit.branch.repository.BranchDataAccess;
import com.roomit.roomit.branch.repository.BranchHolidayRepository;
import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.reservation.service.ReservationService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BranchHolidayService {

    private final BranchDataAccess branchDataAccess;
    private final BranchHolidayRepository holidayRepository;
    private final ReservationService reservationService;

    public List<BranchHolidayInfo> findHolidays(Long branchId, LocalDate from, LocalDate to) {
        findActiveBranch(branchId);
        if (from == null || to == null || to.isBefore(from)) {
            throw new BusinessException(BranchErrorCode.INVALID_HOLIDAY_RANGE);
        }
        return holidayRepository.findAllByBranch_IdAndHolidayDateBetweenOrderByHolidayDate(
                        branchId, from, to).stream().map(BranchHolidayInfo::from).toList();
    }

    @Transactional
    public BranchHolidayInfo create(Long branchId, BranchActor actor, BranchHolidayCreateRequest request) {
        Branch branch = requireManageable(branchId, actor);
        if (holidayRepository.existsByBranch_IdAndHolidayDate(branchId, request.date())) {
            throw new BusinessException(BranchErrorCode.HOLIDAY_ALREADY_EXISTS);
        }
        // 그날 남은 예약이 있으면 휴무일로 등록하지 못하게 막는다. 예약한 손님이 왔는데 문이 닫혀 있는 일을 막기 위해서다.
        reservationService.ensureNoActiveReservationsOnDate(branchId, request.date());
        try {
            return BranchHolidayInfo.from(holidayRepository.saveAndFlush(
                    BranchHoliday.create(branch, request.date(), request.reason())));
        } catch (DataIntegrityViolationException exception) {
            // Concurrent duplicate submissions are also rejected by the DB unique constraint.
            throw new BusinessException(BranchErrorCode.HOLIDAY_ALREADY_EXISTS);
        }
    }

    @Transactional
    public void delete(Long branchId, Long holidayId, BranchActor actor) {
        requireManageable(branchId, actor);
        BranchHoliday holiday = holidayRepository.findByIdAndBranch_Id(holidayId, branchId)
                .orElseThrow(() -> new BusinessException(BranchErrorCode.HOLIDAY_NOT_FOUND));
        holidayRepository.delete(holiday);
    }

    // ADMIN이거나 담당 지점 관리자일 때만 휴무일을 등록·삭제할 수 있다.
    private Branch requireManageable(Long branchId, BranchActor actor) {
        Branch branch = findActiveBranch(branchId);
        if (!actor.canManage(branch)) {
            throw new BusinessException(BranchErrorCode.BRANCH_ADMIN_REQUIRED);
        }
        return branch;
    }

    private Branch findActiveBranch(Long branchId) {
        return branchDataAccess.findByIdAndDeletedAtIsNull(branchId)
                .orElseThrow(() -> new BusinessException(BranchErrorCode.BRANCH_NOT_FOUND));
    }
}
