package com.roomit.roomit.branchapplication.controller;

import com.roomit.roomit.branchapplication.controller.dto.BranchApplicationCreateRequest;
import com.roomit.roomit.branchapplication.controller.dto.BranchApplicationResponse;
import com.roomit.roomit.branchapplication.domain.BranchAdminApplication;
import com.roomit.roomit.branchapplication.service.BranchApplicationService;
import com.roomit.roomit.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "지점 관리자 신청", description = "일반 회원의 지점 관리자 신청 API")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/user/branch-admin-applications")
public class BranchApplicationController {

    private final BranchApplicationService branchApplicationService;

    @Operation(summary = "지점 관리자 신청",
            description = "일반 회원만 신청 가능. 심사 중인 신청은 1건만 가능하고, 거절되면 다시 신청할 수 있음. "
                    + "branchId는 비워도 되고, 넣으면 담당자가 없는 지점이어야 함")
    @PostMapping
    public ResponseEntity<ApiResponse<BranchApplicationResponse>> apply(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody BranchApplicationCreateRequest request) {
        // 신청자는 요청 값이 아니라 로그인 토큰의 회원 ID로 정한다.
        BranchAdminApplication saved = branchApplicationService.apply(
                Long.parseLong(jwt.getSubject()), request.branchId(), request.reason(), request.businessNumber());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(HttpStatus.CREATED, "지점 관리자 신청이 접수되었습니다.",
                        BranchApplicationResponse.from(saved)));
    }

    @Operation(summary = "내 신청 내역 조회", description = "본인의 신청 내역을 최신순으로 조회. 신청한 적이 없으면 빈 목록")
    @GetMapping
    public ApiResponse<List<BranchApplicationResponse>> findMyApplications(@AuthenticationPrincipal Jwt jwt) {
        List<BranchApplicationResponse> data = branchApplicationService
                .findMyApplications(Long.parseLong(jwt.getSubject()))
                .stream().map(BranchApplicationResponse::from).toList();
        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.", data);
    }
}
