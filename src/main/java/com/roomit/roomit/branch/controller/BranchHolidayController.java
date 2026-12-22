package com.roomit.roomit.branch.controller;

import com.roomit.roomit.branch.controller.dto.BranchHolidayCreateRequest;
import com.roomit.roomit.branch.controller.dto.BranchHolidayInfo;
import com.roomit.roomit.branch.exception.BranchErrorCode;
import com.roomit.roomit.branch.service.BranchHolidayService;
import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class BranchHolidayController {

    private final BranchHolidayService holidayService;

    @GetMapping("/api/branches/{branchId}/holidays")
    public ApiResponse<List<BranchHolidayInfo>> findHolidays(
            @PathVariable Long branchId,
            @RequestParam LocalDate from,
            @RequestParam LocalDate to) {
        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.",
                holidayService.findHolidays(branchId, from, to));
    }

    // 임시 휴무 등록·삭제는 담당 지점의 BRANCH_ADMIN만 가능
    @PostMapping("/api/branch-admin/branches/{branchId}/holidays")
    public ResponseEntity<ApiResponse<BranchHolidayInfo>> createHoliday(
            @PathVariable Long branchId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody BranchHolidayCreateRequest request) {
        requireBranchAdminRole(jwt);
        BranchHolidayInfo data = holidayService.create(branchId, currentMemberId(jwt), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(HttpStatus.CREATED, "휴무일이 등록되었습니다.", data));
    }

    // 임시 휴무 등록·삭제는 담당 지점의 BRANCH_ADMIN만 가능
    @DeleteMapping("/api/branch-admin/branches/{branchId}/holidays/{holidayId}")
    public ResponseEntity<Void> deleteHoliday(
            @PathVariable Long branchId,
            @PathVariable Long holidayId,
            @AuthenticationPrincipal Jwt jwt) {
        requireBranchAdminRole(jwt);
        holidayService.delete(branchId, holidayId, currentMemberId(jwt));
        return ResponseEntity.noContent().build();
    }

    private void requireBranchAdminRole(Jwt jwt) {
        // SecurityConfig role hierarchy lets ADMIN inherit BRANCH_ADMIN, so enforce the exact role here.
        if (jwt == null || !"BRANCH_ADMIN".equals(jwt.getClaimAsString("role"))) {
            throw new BusinessException(BranchErrorCode.BRANCH_ADMIN_REQUIRED);
        }
    }

    private Long currentMemberId(Jwt jwt) {
        if (jwt == null) {
            throw new BusinessException(BranchErrorCode.BRANCH_ADMIN_REQUIRED);
        }
        return Long.parseLong(jwt.getSubject());
    }
}
