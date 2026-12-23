package com.roomit.roomit.branch.service;

import com.roomit.roomit.branch.controller.dto.BranchOperatingHourInfo;
import com.roomit.roomit.branch.controller.dto.BranchOperatingHourRequest;
import com.roomit.roomit.branch.domain.Branch;
import com.roomit.roomit.branch.domain.BranchOperatingHour;
import com.roomit.roomit.branch.exception.BranchOperatingHourErrorCode;
import com.roomit.roomit.branch.exception.BranchErrorCode;
import com.roomit.roomit.branch.repository.BranchDataAccess;
import com.roomit.roomit.branch.repository.BranchOperatingHourDataAccess;
import com.roomit.roomit.global.exception.BusinessException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class BranchOperatingHourService {

    @Autowired
    private BranchOperatingHourDataAccess operatingHourDataAccess;

    @Autowired
    private BranchDataAccess branchDataAccess;

    public List<BranchOperatingHourInfo> getOperatingHours(Long branchId) {
        findActiveBranch(branchId);
        return operatingHourDataAccess.findAllByBranch_IdOrderByDayOfWeek(branchId)
                .stream().map(BranchOperatingHourInfo::from).toList();
    }

    @Transactional
    public BranchOperatingHourInfo saveOperatingHours(Long branchId, BranchActor actor,
                                                       BranchOperatingHourRequest request) {
        Branch branch = findActiveBranch(branchId);
        // ADMIN은 모든 지점, 지점 관리자는 본인에게 배정된 지점의 운영시간만 변경할 수 있다.
        if (!actor.canManage(branch)) {
            throw new BusinessException(BranchErrorCode.BRANCH_ADMIN_REQUIRED);
        }
        validateHours(request);
        short dayOfWeek = request.dayOfWeek().shortValue();
        BranchOperatingHour operatingHour = operatingHourDataAccess
                .findByBranch_IdAndDayOfWeek(branchId, dayOfWeek)
                .orElseGet(() -> BranchOperatingHour.create(branch, dayOfWeek,
                        request.openTime(), request.closeTime(), request.closed()));
        operatingHour.updateHours(request.openTime(), request.closeTime(), request.closed());
        return BranchOperatingHourInfo.from(operatingHourDataAccess.save(operatingHour));
    }

    private Branch findActiveBranch(Long branchId) {
        return branchDataAccess.findById(branchId)
                .filter(branch -> branch.getDeletedAt() == null)
                .orElseThrow(() -> new BusinessException(BranchOperatingHourErrorCode.BRANCH_NOT_FOUND));
    }

    // 휴무일은 시간이 없어야 하고, 영업일은 시작 시간보다 종료 시간이 늦어야 한다.
    private void validateHours(BranchOperatingHourRequest request) {
        boolean valid = request.closed()
                ? request.openTime() == null && request.closeTime() == null
                : request.openTime() != null && request.closeTime() != null
                    && request.closeTime().isAfter(request.openTime());
        if (!valid) {
            throw new BusinessException(BranchOperatingHourErrorCode.INVALID_OPERATING_HOURS);
        }
    }
}
