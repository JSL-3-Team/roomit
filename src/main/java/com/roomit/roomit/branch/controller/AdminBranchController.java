package com.roomit.roomit.branch.controller;

import com.roomit.roomit.branch.controller.dto.BranchInfo;
import com.roomit.roomit.branch.controller.dto.BranchStatusUpdateRequest;
import com.roomit.roomit.branch.controller.dto.BranchUpdateRequest;
import com.roomit.roomit.branch.service.BranchService;
import com.roomit.roomit.global.response.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/branches")
public class AdminBranchController {
    private final BranchService branchService;

    public AdminBranchController(BranchService branchService) {
        this.branchService = branchService;
    }

    // 전체 관리자 권한으로 지점 기본 정보를 수정, 만약 주소 변경 시 Kakao 좌표도 갱신
    @PutMapping("/{branchId}")
    public ApiResponse<BranchInfo> updateBranch(@PathVariable Long branchId,
                                                @Valid @RequestBody BranchUpdateRequest request) {
        return new ApiResponse<>(HttpStatus.OK, "수정에 성공했습니다.",
                branchService.updateBranch(branchId, request));
    }

    // 지점 영업 상태만 별도로 변경
    @PatchMapping("/{branchId}/status")
    public ApiResponse<BranchInfo> changeStatus(@PathVariable Long branchId,
                                                @Valid @RequestBody BranchStatusUpdateRequest request) {
        return new ApiResponse<>(HttpStatus.OK, "상태 변경에 성공했습니다.",
                branchService.changeStatus(branchId, request.status()));
    }

    // 지점 행을 보존하고 deletedAt을 기록하는 Soft Delete를 수행
    @DeleteMapping("/{branchId}")
    public ResponseEntity<Void> deleteBranch(@PathVariable Long branchId) {
        branchService.deleteBranch(branchId);
        return ResponseEntity.noContent().build();
    }
}
