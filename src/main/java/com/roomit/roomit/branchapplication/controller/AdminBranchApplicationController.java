package com.roomit.roomit.branchapplication.controller;

import com.roomit.roomit.branchapplication.controller.dto.AdminBranchApplicationResponse;
import com.roomit.roomit.branchapplication.controller.dto.BranchApplicationRejectRequest;
import com.roomit.roomit.branchapplication.domain.ApplicationStatus;
import com.roomit.roomit.branchapplication.service.BranchApplicationService;
import com.roomit.roomit.global.pagination.Pagination;
import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.global.response.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// SecurityConfig의 /api/admin/** 규칙에 따라 ADMIN만 접근 가능
@Tag(name = "지점 관리자 신청 심사 (관리자)", description = "전체 관리자의 지점 관리자 신청 조회, 승인, 거절 API")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/branch-admin-applications")
public class AdminBranchApplicationController {

    private final BranchApplicationService branchApplicationService;

    @Operation(summary = "신청 목록 조회",
            description = "status: PENDING(심사 중) / APPROVED(승인) / REJECTED(거절), 비우면 전체. 최신순, page는 0부터 시작")
    @GetMapping
    public ApiResponse<PageResponse<AdminBranchApplicationResponse>> searchApplications(
            @RequestParam(name = "status", required = false) ApplicationStatus status,
            @RequestParam(name = "page", defaultValue = Pagination.DEFAULT_PAGE) int page,
            @RequestParam(name = "size", defaultValue = Pagination.DEFAULT_SIZE) int size) {
        Page<AdminBranchApplicationResponse> result = branchApplicationService
                .searchApplications(status, page, size)
                .map(AdminBranchApplicationResponse::from);
        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.", PageResponse.from(result));
    }

    @Operation(summary = "신청 승인",
            description = "회원 권한을 BRANCH_ADMIN으로 바꾸고, 지점을 골라 신청했으면 담당자로 지정. "
                    + "회원은 토큰을 갱신하거나 다시 로그인해야 새 권한이 적용됨")
    @PostMapping("/{applicationId}/approve")
    public ApiResponse<Void> approve(@PathVariable("applicationId") Long applicationId,
                                     @AuthenticationPrincipal Jwt jwt) {
        // 처리한 관리자는 로그인 토큰의 회원 ID로 기록한다.
        branchApplicationService.approve(applicationId, Long.parseLong(jwt.getSubject()));
        return new ApiResponse<>(HttpStatus.OK, "신청을 승인했습니다.", null);
    }

    @Operation(summary = "신청 거절", description = "거절 사유 필수. 회원 권한은 바뀌지 않고, 회원은 다시 신청할 수 있음")
    @PostMapping("/{applicationId}/reject")
    public ApiResponse<Void> reject(@PathVariable("applicationId") Long applicationId,
                                    @AuthenticationPrincipal Jwt jwt,
                                    @Valid @RequestBody BranchApplicationRejectRequest request) {
        branchApplicationService.reject(applicationId, Long.parseLong(jwt.getSubject()), request.rejectReason());
        return new ApiResponse<>(HttpStatus.OK, "신청을 거절했습니다.", null);
    }
}
