package com.roomit.roomit.space.controller;

import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.space.controller.dto.SpaceCreateRequest;
import com.roomit.roomit.space.controller.dto.SpaceInfo;
import com.roomit.roomit.space.controller.dto.SpaceUpdateRequest;
import com.roomit.roomit.space.service.SpaceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// SecurityConfig의 /api/branch-admin/** 규칙을 적용하고, 서비스에서 담당 지점을 확인한다.
@RestController
@RequestMapping("/api/branch-admin/branches/{branchId}/spaces")
@Tag(name = "공간 관리 (지점 관리자)", description = "담당 지점에 속한 공간을 관리하는 API")
@SecurityRequirement(name = "bearerAuth")
public class BranchAdminSpaceController {
    private final SpaceService spaceService;

    public BranchAdminSpaceController(SpaceService spaceService) {
        this.spaceService = spaceService;
    }

    @PostMapping
    @Operation(summary = "담당 지점에 공간 등록", description = "로그인한 지점 관리자가 담당하는 지점에 새 공간을 등록합니다.")
    public ResponseEntity<ApiResponse<SpaceInfo>> createSpace(
            @PathVariable Long branchId,
            @Valid @RequestBody SpaceCreateRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        SpaceInfo data = spaceService.createSpaceForBranchAdmin(branchId, memberId(jwt), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(HttpStatus.CREATED, "등록 성공했습니다.", data));
    }

    @PutMapping("/{spaceId}")
    @Operation(summary = "담당 지점 공간 수정", description = "담당 지점에 속한 공간의 이름, 수용 인원, 시간당 가격과 상태를 수정합니다.")
    public ApiResponse<SpaceInfo> updateSpace(
            @PathVariable Long branchId,
            @PathVariable Long spaceId,
            @Valid @RequestBody SpaceUpdateRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return new ApiResponse<>(HttpStatus.OK, "수정에 성공했습니다.",
                spaceService.updateSpaceForBranchAdmin(branchId, spaceId, memberId(jwt), request));
    }

    @DeleteMapping("/{spaceId}")
    @Operation(summary = "담당 지점 공간 삭제", description = "담당 지점에 속한 공간의 삭제 시각을 기록합니다.")
    public ResponseEntity<Void> deleteSpace(
            @PathVariable Long branchId,
            @PathVariable Long spaceId,
            @AuthenticationPrincipal Jwt jwt) {
        spaceService.deleteSpaceForBranchAdmin(branchId, spaceId, memberId(jwt));
        return ResponseEntity.noContent().build();
    }

    // JWT subject에 저장된 로그인 회원 ID를 사용한다. 요청 본문이나 URL의 회원 ID는 권한 판단에 쓰지 않는다.
    private Long memberId(Jwt jwt) {
        return Long.parseLong(jwt.getSubject());
    }
}
