package com.roomit.roomit.branch.controller;

import com.roomit.roomit.branch.controller.dto.BranchCreateRequest;
import com.roomit.roomit.branch.controller.dto.BranchInfo;
import com.roomit.roomit.branch.exception.BranchErrorCode;
import com.roomit.roomit.branch.service.BranchImageService;
import com.roomit.roomit.branch.service.BranchService;
import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.global.response.ApiResponse;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/branch-admin/branches")
@Tag(name = "지점 관리 (지점 관리자)", description = "지점 관리자의 지점 생성 및 사진 등록 API")
@SecurityRequirement(name = "bearerAuth")
public class BranchAdminBranchController {

    private final BranchService branchService;
    private final BranchImageService branchImageService;

    public BranchAdminBranchController(BranchService branchService, BranchImageService branchImageService) {
        this.branchService = branchService;
        this.branchImageService = branchImageService;
    }

    // BRANCH_ADMIN 전용 경로에서 JWT 회원 ID를 지점 담당자로 연결해 생성한다.
    @PostMapping
    public ResponseEntity<ApiResponse<BranchInfo>> createBranch(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody BranchCreateRequest request) {
        Long memberId = requireBranchAdmin(jwt);
        BranchInfo data = branchService.createBranch(memberId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(HttpStatus.CREATED, "생성에 성공했습니다.", data));
    }

    // 사진 등록도 토큰 회원 ID를 서비스에 전달해 지점 소유권을 확인한다.
    @PostMapping(value = "/{branchId}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<List<String>>> addImages(
            @PathVariable Long branchId,
            @AuthenticationPrincipal Jwt jwt,
            @RequestPart("files") List<MultipartFile> files) {
        Long memberId = requireBranchAdmin(jwt);
        List<String> images = branchImageService.addImages(branchId, memberId, files);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(HttpStatus.CREATED, "지점 사진을 등록했습니다.", images));
    }

    private Long requireBranchAdmin(Jwt jwt) {
        // ADMIN은 역할 계층으로 이 API에도 접근 가능하므로, 여기서는 BRANCH_ADMIN 토큰만 허용한다.
        if (jwt == null || !"BRANCH_ADMIN".equals(jwt.getClaimAsString("role"))) {
            throw new BusinessException(BranchErrorCode.BRANCH_ADMIN_REQUIRED);
        }
        try {
            // JWT subject는 로그인 회원 ID이며, 요청 본문에서 관리자 ID를 받지 않는다.
            return Long.parseLong(jwt.getSubject());
        } catch (NumberFormatException exception) {
            throw new BusinessException(BranchErrorCode.BRANCH_ADMIN_REQUIRED);
        }
    }
}
