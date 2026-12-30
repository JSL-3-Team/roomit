package com.roomit.roomit.branch.controller;

import com.roomit.roomit.branch.controller.dto.BranchAdminMemberInfo;
import com.roomit.roomit.branch.controller.dto.BranchAdminMemberUpdateRequest;
import com.roomit.roomit.branch.controller.dto.BranchInfo;
import com.roomit.roomit.branch.controller.dto.BranchStatusUpdateRequest;
import com.roomit.roomit.branch.controller.dto.BranchUpdateRequest;
import com.roomit.roomit.branch.service.BranchService;
import com.roomit.roomit.global.response.ApiResponse;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;


@RestController
@RequestMapping("/api/admin/branches")
@Tag(name = "지점 관리 (관리자)", description = "전체 관리자의 지점 정보 및 운영 상태 관리 API")
@SecurityRequirement(name = "bearerAuth")
public class AdminBranchController {
    private final BranchService branchService;

    public AdminBranchController(BranchService branchService) {
        this.branchService = branchService;
    }

    // 생성과 사진 등록은 ADMIN도 BranchAdminBranchController의 API를 함께 사용한다.
    // 전체 관리자 권한으로 지점 기본 정보를 수정, 만약 주소 변경 시 Kakao 좌표도 갱신
    @PutMapping("/{branchId}")
    @Operation(summary = "지점 정보 수정", description = "지점명, 주소, 전화번호를 수정합니다. 주소 변경 시 Kakao에서 좌표를 다시 조회합니다.")
    public ApiResponse<BranchInfo> updateBranch(@PathVariable Long branchId,
                                                @Valid @RequestBody BranchUpdateRequest request) {
        return new ApiResponse<>(HttpStatus.OK, "수정에 성공했습니다.",
                branchService.updateBranch(branchId, request));
    }

    // 지점 영업 상태만 별도로 변경
    @PatchMapping("/{branchId}/status")
    @Operation(summary = "지점 운영 상태 변경", description = "지점 상태를 OPEN, CLOSED, TERMINATED 중 하나로 변경합니다. 승인 대기(PENDING) 지점을 OPEN으로 바꾸면 승인됩니다.")
    public ApiResponse<BranchInfo> changeStatus(@PathVariable Long branchId,
                                                @Valid @RequestBody BranchStatusUpdateRequest request) {
        return new ApiResponse<>(HttpStatus.OK, "상태 변경에 성공했습니다.",
                branchService.changeStatus(branchId, request.status()));
    }

    // 현재 담당자 조회. 담당자의 회원 ID는 공개하지 않도록 손님용 지점 조회가 아니라 ADMIN 전용 API로 제공한다.
    @GetMapping("/{branchId}/admin-member")
    @Operation(summary = "지점 담당자 조회", description = "지점의 현재 담당자 회원 ID를 조회합니다. 담당자가 없으면 branchAdminMemberId가 null입니다.")
    public ApiResponse<BranchAdminMemberInfo> getBranchAdmin(@PathVariable Long branchId) {
        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.", branchService.getBranchAdmin(branchId));
    }

    // 담당 지점 관리자를 지정하거나 해제
    @PatchMapping("/{branchId}/admin-member")
    @Operation(summary = "지점 담당자 지정", description = "활성 상태의 BRANCH_ADMIN 회원을 담당자로 지정합니다. branchAdminMemberId가 null이면 지정을 해제합니다.")
    public ApiResponse<Void> changeBranchAdmin(@PathVariable Long branchId,
                                               @RequestBody BranchAdminMemberUpdateRequest request) {
        branchService.changeBranchAdmin(branchId, request.branchAdminMemberId());
        return new ApiResponse<>(HttpStatus.OK, "담당자 변경에 성공했습니다.", null);
    }

    // 지점 행을 보존하고 deletedAt을 기록하는 Soft Delete를 수행
    @DeleteMapping("/{branchId}")
    @Operation(summary = "지점 삭제", description = "지점 데이터를 보존하고 삭제 시각을 기록합니다. 삭제된 지점은 일반 조회에서 제외됩니다.")
    public ResponseEntity<Void> deleteBranch(@PathVariable Long branchId) {
        branchService.deleteBranch(branchId);
        return ResponseEntity.noContent().build();
    }
}
