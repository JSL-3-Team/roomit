package com.roomit.roomit.branch.controller;

import com.roomit.roomit.branch.controller.dto.BranchHolidayCreateRequest;
import com.roomit.roomit.branch.controller.dto.BranchHolidayInfo;
import com.roomit.roomit.branch.service.BranchActor;
import com.roomit.roomit.branch.service.BranchHolidayService;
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

    // 임시 휴무 등록·삭제는 ADMIN 또는 담당 지점의 BRANCH_ADMIN만 가능
    @PostMapping("/api/branch-admin/branches/{branchId}/holidays")
    public ResponseEntity<ApiResponse<BranchHolidayInfo>> createHoliday(
            @PathVariable Long branchId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody BranchHolidayCreateRequest request) {
        BranchHolidayInfo data = holidayService.create(branchId, BranchActor.from(jwt), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(HttpStatus.CREATED, "휴무일이 등록되었습니다.", data));
    }

    // 임시 휴무 등록·삭제는 ADMIN 또는 담당 지점의 BRANCH_ADMIN만 가능
    @DeleteMapping("/api/branch-admin/branches/{branchId}/holidays/{holidayId}")
    public ResponseEntity<Void> deleteHoliday(
            @PathVariable Long branchId,
            @PathVariable Long holidayId,
            @AuthenticationPrincipal Jwt jwt) {
        holidayService.delete(branchId, holidayId, BranchActor.from(jwt));
        return ResponseEntity.noContent().build();
    }
}
