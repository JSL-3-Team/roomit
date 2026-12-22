package com.roomit.roomit.branch.controller;

import com.roomit.roomit.branch.controller.dto.BranchCreateRequest;
import com.roomit.roomit.branch.controller.dto.BranchInfo;
import com.roomit.roomit.branch.service.BranchService;
import com.roomit.roomit.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;


import java.util.List;

@RestController
@RequestMapping("/api/branches")
@Tag(name = "지점", description = "등록된 지점 목록 및 상세 조회 API")
public class BranchController {

    private final BranchService branchService;

    public BranchController(BranchService branchService) {
        this.branchService = branchService;
    }

    @GetMapping
    @Operation(summary = "지점 목록 조회", description = "삭제되지 않은 등록 지점의 목록을 조회합니다.")
    public ApiResponse<List<BranchInfo>> getBranches() {
        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.", branchService.getBranches());
    }

    @PostMapping
    @Operation(summary = "지점 등록", description = "주소를 기준으로 Kakao에서 좌표를 조회한 뒤 지점을 등록합니다.")
    public ResponseEntity<ApiResponse<BranchInfo>> createBranch(
            @Valid @RequestBody BranchCreateRequest request
    ) {
        BranchInfo data = branchService.createBranch(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(HttpStatus.CREATED, "생성에 성공했습니다.", data));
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
}
