package com.roomit.roomit.space.controller;

import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.space.controller.dto.SpaceCreateRequest;
import com.roomit.roomit.space.controller.dto.SpaceInfo;
import com.roomit.roomit.space.controller.dto.SpaceUpdateRequest;
import com.roomit.roomit.branch.service.BranchActor;
import com.roomit.roomit.space.service.SpaceImageService;
import com.roomit.roomit.space.service.SpaceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

// SecurityConfig의 /api/branch-admin/** 규칙을 적용하고, 서비스에서 담당 지점을 확인한다.
@RestController
@RequestMapping("/api/branch-admin/branches/{branchId}/spaces")
@Tag(name = "공간 관리 (지점 관리자)", description = "담당 지점에 속한 공간을 관리하는 API")
@SecurityRequirement(name = "bearerAuth")
public class BranchAdminSpaceController {
    private final SpaceService spaceService;
    private final SpaceImageService spaceImageService;

    public BranchAdminSpaceController(SpaceService spaceService, SpaceImageService spaceImageService) {
        this.spaceService = spaceService;
        this.spaceImageService = spaceImageService;
    }

    @PostMapping
    @Operation(summary = "담당 지점에 공간 등록", description = "로그인한 지점 관리자가 담당하는 지점에 새 공간을 등록합니다.")
    public ResponseEntity<ApiResponse<SpaceInfo>> createSpace(
            @PathVariable Long branchId,
            @Valid @RequestBody SpaceCreateRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        // 로그인 토큰의 역할과 회원 ID를 넘겨, 서비스에서 지점 관리 권한을 확인한다.
        SpaceInfo data = spaceService.createSpaceForBranchAdmin(branchId, BranchActor.from(jwt), request);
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
                spaceService.updateSpaceForBranchAdmin(branchId, spaceId, BranchActor.from(jwt), request));
    }

    @DeleteMapping("/{spaceId}")
    @Operation(summary = "담당 지점 공간 삭제", description = "담당 지점에 속한 공간의 삭제 시각을 기록합니다.")
    public ResponseEntity<Void> deleteSpace(
            @PathVariable Long branchId,
            @PathVariable Long spaceId,
            @AuthenticationPrincipal Jwt jwt) {
        spaceService.deleteSpaceForBranchAdmin(branchId, spaceId, BranchActor.from(jwt));
        return ResponseEntity.noContent().build();
    }

    // 서비스에서 ADMIN이거나 담당 지점 관리자인지 확인한다.
    @PostMapping(value = "/{spaceId}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "공간 사진 등록", description = "공간에 사진을 추가합니다. 전체 관리자는 모든 지점, 지점 관리자는 담당 지점의 공간만 가능합니다.")
    public ResponseEntity<ApiResponse<List<String>>> addImages(
            @PathVariable Long branchId,
            @PathVariable Long spaceId,
            @AuthenticationPrincipal Jwt jwt,
            @RequestPart("files") List<MultipartFile> files) {
        List<String> images = spaceImageService.addImages(branchId, spaceId, BranchActor.from(jwt), files);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(HttpStatus.CREATED, "공간 사진을 등록했습니다.", images));
    }

    @DeleteMapping("/{spaceId}/images/{imageId}")
    @Operation(summary = "공간 사진 삭제", description = "공간 사진 한 장을 삭제합니다. 전체 관리자는 모든 지점, 지점 관리자는 담당 지점의 공간만 가능합니다.")
    public ResponseEntity<Void> deleteImage(
            @PathVariable Long branchId,
            @PathVariable Long spaceId,
            @PathVariable Long imageId,
            @AuthenticationPrincipal Jwt jwt) {
        spaceImageService.deleteImage(branchId, spaceId, imageId, BranchActor.from(jwt));
        return ResponseEntity.noContent().build();
    }
}
