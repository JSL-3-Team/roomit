package com.roomit.roomit.branch.controller;

import com.roomit.roomit.branch.controller.dto.BranchCreateRequest;
import com.roomit.roomit.branch.controller.dto.BranchInfo;
import com.roomit.roomit.branch.service.BranchActor;
import com.roomit.roomit.branch.service.BranchImageService;
import com.roomit.roomit.branch.service.BranchService;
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
@Tag(name = "지점 관리 (지점 관리자)", description = "지점 관리자와 전체 관리자의 지점 생성 및 사진 등록·삭제 API")
@SecurityRequirement(name = "bearerAuth")
public class BranchAdminBranchController {

    private final BranchService branchService;
    private final BranchImageService branchImageService;

    public BranchAdminBranchController(BranchService branchService, BranchImageService branchImageService) {
        this.branchService = branchService;
        this.branchImageService = branchImageService;
    }

    // BRANCH_ADMIN이 등록하면 본인이 담당자가 되고, ADMIN이 등록하면 담당자 미지정 상태로 생성한다.
    @PostMapping
    public ResponseEntity<ApiResponse<BranchInfo>> createBranch(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody BranchCreateRequest request) {
        BranchInfo data = branchService.createBranch(BranchActor.from(jwt), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(HttpStatus.CREATED, "생성에 성공했습니다.", data));
    }

    // 서비스에서 ADMIN이거나 담당 지점 관리자인지 확인한다.
    @PostMapping(value = "/{branchId}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<List<String>>> addImages(
            @PathVariable Long branchId,
            @AuthenticationPrincipal Jwt jwt,
            @RequestPart("files") List<MultipartFile> files) {
        List<String> images = branchImageService.addImages(branchId, BranchActor.from(jwt), files);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(HttpStatus.CREATED, "지점 사진을 등록했습니다.", images));
    }

    // 사진 삭제도 서비스에서 ADMIN이거나 담당 지점 관리자인지 확인한다.
    @DeleteMapping("/{branchId}/images/{imageId}")
    public ResponseEntity<Void> deleteImage(
            @PathVariable Long branchId,
            @PathVariable Long imageId,
            @AuthenticationPrincipal Jwt jwt) {
        branchImageService.deleteImage(branchId, imageId, BranchActor.from(jwt));
        return ResponseEntity.noContent().build();
    }
}
