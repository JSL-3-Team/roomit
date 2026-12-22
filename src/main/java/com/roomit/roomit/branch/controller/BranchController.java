package com.roomit.roomit.branch.controller;

import com.roomit.roomit.branch.controller.dto.BranchCreateRequest;
import com.roomit.roomit.branch.controller.dto.BranchInfo;
import com.roomit.roomit.branch.service.BranchImageService;
import com.roomit.roomit.branch.service.BranchService;
import com.roomit.roomit.global.response.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;


import java.util.List;

@RestController
@RequestMapping("/api/branches")
public class BranchController {

    private final BranchService branchService;
    private final BranchImageService branchImageService;

    public BranchController(BranchService branchService, BranchImageService branchImageService) {
        this.branchService = branchService;
        this.branchImageService = branchImageService;
    }

    @GetMapping
    public ApiResponse<List<BranchInfo>> getBranches() {
        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.", branchService.getBranches());
    }

    @PostMapping
    public ResponseEntity<ApiResponse<BranchInfo>> createBranch(
            @Valid @RequestBody BranchCreateRequest request
    ) {
        BranchInfo data = branchService.createBranch(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(HttpStatus.CREATED, "생성에 성공했습니다.", data));
    }

    @GetMapping("/{branchId}")
    public ApiResponse<BranchInfo> getBranch(@PathVariable Long branchId) {
        return new ApiResponse<>(
                HttpStatus.OK,
                "조회에 성공했습니다.",
                branchService.getBranch(branchId)
        );
    }

    @GetMapping("/{branchId}/images/{imageId}")
    public ResponseEntity<InputStreamResource> getImage(@PathVariable Long branchId, @PathVariable Long imageId) {
        var image = branchImageService.download(branchId, imageId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.response().contentType()))
                .contentLength(image.response().contentLength())
                .body(new InputStreamResource(image));
    }
}
