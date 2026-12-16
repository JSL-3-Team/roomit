package com.roomit.roomit.branch.service;

import com.roomit.roomit.branch.controller.dto.BranchCreateRequest;
import com.roomit.roomit.branch.controller.dto.BranchInfo;
import com.roomit.roomit.branch.client.KakaoLocalClient;
import com.roomit.roomit.branch.domain.Branch;
import com.roomit.roomit.branch.exception.BranchErrorCode;
import com.roomit.roomit.branch.repository.BranchDataAccess;
import com.roomit.roomit.global.exception.BusinessException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class BranchService {

    private final BranchDataAccess branchDataAccess;
    private final KakaoLocalClient kakaoLocalClient;

    public BranchService(BranchDataAccess branchDataAccess, KakaoLocalClient kakaoLocalClient){
        this.branchDataAccess = branchDataAccess;
        this.kakaoLocalClient = kakaoLocalClient;
    }

    public List<BranchInfo> getBranches(){
        return branchDataAccess.findAll()
                .stream()
                .map(BranchInfo::from)
                .toList();
    }

    public BranchInfo createBranch(BranchCreateRequest request) {
        // 등록 요청에는 좌표 대신 주소를 받고, 카카오에서 조회한 좌표를 저장
        KakaoLocalClient.Coordinates coordinates = kakaoLocalClient.findCoordinates(request.address());
        Branch branch = Branch.create(
                request.name(),
                request.address(),
                request.phoneNumber(),
                coordinates.latitude(),
                coordinates.longitude(),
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
