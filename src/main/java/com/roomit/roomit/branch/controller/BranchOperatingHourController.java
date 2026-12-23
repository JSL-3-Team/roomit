package com.roomit.roomit.branch.controller;

import com.roomit.roomit.branch.controller.dto.BranchOperatingHourInfo;
import com.roomit.roomit.branch.controller.dto.BranchOperatingHourRequest;
import com.roomit.roomit.branch.service.BranchActor;
import com.roomit.roomit.branch.service.BranchOperatingHourService;
import com.roomit.roomit.global.response.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping
public class BranchOperatingHourController {

    @Autowired
    private BranchOperatingHourService operatingHourService;

    @GetMapping("/api/branches/{branchId}/operating-hours")
    // 지점의 요일별 운영시간을 조회
    public ApiResponse<List<BranchOperatingHourInfo>> getOperatingHours(@PathVariable Long branchId) {
        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.",
                operatingHourService.getOperatingHours(branchId));
    }

    @PutMapping("/api/branch-admin/branches/{branchId}/operating-hours")
    // 요일별 운영시간 등록·수정은 ADMIN 또는 담당 지점의 BRANCH_ADMIN만 가능하다.
    public ResponseEntity<ApiResponse<BranchOperatingHourInfo>> saveOperatingHours(
            @PathVariable Long branchId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody BranchOperatingHourRequest request) {
        BranchOperatingHourInfo data = operatingHourService.saveOperatingHours(
                branchId, BranchActor.from(jwt), request);
        return ResponseEntity.ok(new ApiResponse<>(HttpStatus.OK, "저장에 성공했습니다.", data));
    }
}
