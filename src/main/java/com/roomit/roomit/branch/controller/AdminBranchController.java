package com.roomit.roomit.branch.controller;

import com.roomit.roomit.branch.controller.dto.BranchInfo;
import com.roomit.roomit.branch.controller.dto.BranchCreateRequest;
import com.roomit.roomit.branch.controller.dto.BranchStatusUpdateRequest;
import com.roomit.roomit.branch.controller.dto.BranchUpdateRequest;
import com.roomit.roomit.branch.service.BranchImageService;
import com.roomit.roomit.branch.service.BranchService;
import com.roomit.roomit.global.response.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/admin/branches")
public class AdminBranchController {
    private final BranchService branchService;
    private final BranchImageService branchImageService;

    public AdminBranchController(BranchService branchService, BranchImageService branchImageService) {
        this.branchService = branchService;
        this.branchImageService = branchImageService;
    }

    // 지점 생성은 전체 관리자만 할 수 있다.
    @PostMapping
    public ResponseEntity<ApiResponse<BranchInfo>> createBranch(
            @Valid @RequestBody BranchCreateRequest request) {
        BranchInfo data = branchService.createBranch(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(HttpStatus.CREATED, "생성에 성공했습니다.", data));
    }

    @PostMapping(value = "/{branchId}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<List<String>>> addImages(@PathVariable Long branchId,
                                                                @RequestPart("files") List<MultipartFile> files) {
        List<String> images = branchImageService.addImages(branchId, files);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(HttpStatus.CREATED, "지점 사진을 등록했습니다.", images));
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
