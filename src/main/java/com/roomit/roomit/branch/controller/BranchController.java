package com.roomit.roomit.branch.controller;

import com.roomit.roomit.branch.controller.dto.BranchInfo;
import com.roomit.roomit.branch.service.BranchImageService;
import com.roomit.roomit.branch.service.BranchService;
import com.roomit.roomit.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/branches")
@Tag(name = "지점", description = "등록된 지점 목록 및 상세 조회 API")
public class BranchController {

    private final BranchService branchService;
    private final BranchImageService branchImageService;

    public BranchController(BranchService branchService, BranchImageService branchImageService) {
        this.branchService = branchService;
        this.branchImageService = branchImageService;
    }

    @GetMapping
    @Operation(summary = "지점 목록 조회", description = "운영 중(OPEN)과 운영 중단(CLOSED) 지점의 목록을 조회합니다.")
    public ApiResponse<List<BranchInfo>> getBranches() {
        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.", branchService.getBranches());
    }

    // 메인 화면에는 지금 예약할 수 있는 운영 중 지점만 보여준다.
    @GetMapping("/main")
    @Operation(summary = "메인 화면 지점 목록 조회", description = "운영 중(OPEN)인 지점의 목록을 조회합니다.")
    public ApiResponse<List<BranchInfo>> getMainBranches() {
        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.", branchService.getMainBranches());
    }

    @GetMapping("/{branchId}")
    @Operation(summary = "지점 상세 조회", description = "지점 ID로 등록 지점 정보를 조회합니다.")
    public ApiResponse<BranchInfo> getBranch(@PathVariable Long branchId) {
        return new ApiResponse<>(
                HttpStatus.OK,
                "조회에 성공했습니다.",
                branchService.getBranch(branchId)
        );
    }

    @GetMapping("/{branchId}/images/{imageId}")
    public ResponseEntity<InputStreamResource> getImage(
            @PathVariable Long branchId,
            @PathVariable Long imageId) {
        var image = branchImageService.download(branchId, imageId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.response().contentType()))
                .contentLength(image.response().contentLength())
                .body(new InputStreamResource(image));
    }
}