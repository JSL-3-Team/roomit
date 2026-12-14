package com.roomit.roomit.branch.service;

import com.roomit.roomit.branch.controller.dto.BranchCreateRequest;
import com.roomit.roomit.branch.controller.dto.BranchInfo;
import com.roomit.roomit.branch.domain.Branch;
import com.roomit.roomit.branch.exception.BranchErrorCode;
import com.roomit.roomit.branch.repository.BranchDataAccess;
import com.roomit.roomit.global.exception.BusinessException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class BranchService {

    private final BranchDataAccess branchDataAccess;

    public BranchService(BranchDataAccess branchDataAccess){
        this.branchDataAccess = branchDataAccess;
    }

    public List<BranchInfo> getBranches(){
        return branchDataAccess.findAll()
                .stream()
                .map(BranchInfo::from)
                .toList();
    }

    public BranchInfo createBranch(BranchCreateRequest request) {
        Branch branch = Branch.create(
                request.name(),
                request.address(),
                request.phoneNumber(),
                request.latitude(),
                request.longitude(),
                request.googlePlaceId(),
                request.reservationUrl()
        );
        return BranchInfo.from(branchDataAccess.save(branch));
    }

    public BranchInfo getBranch(Long branchId){
        Branch branch = branchDataAccess.findById(branchId)
                .orElseThrow(() -> new BusinessException(BranchErrorCode.BRANCH_NOT_FOUND));

        return BranchInfo.from(branch);
    }
}
