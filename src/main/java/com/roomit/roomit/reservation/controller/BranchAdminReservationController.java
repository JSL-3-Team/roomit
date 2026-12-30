package com.roomit.roomit.reservation.controller;

import com.roomit.roomit.branch.service.BranchActor;
import com.roomit.roomit.global.pagination.Pagination;
import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.global.response.PageResponse;
import com.roomit.roomit.reservation.controller.dto.ReservationResponse;
import com.roomit.roomit.reservation.service.BranchAdminReservationService;
import com.roomit.roomit.reservation.service.ReservationSortType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "예약 관리 (지점 관리자)", description = "담당 지점의 예약 조회 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/branch-admin/branches/{branchId}/reservations")
public class BranchAdminReservationController {

    private final BranchAdminReservationService branchAdminReservationService;

    @Operation(summary = "지점 예약 목록 조회",
            description = "담당 지점의 예약 전체. sort: LATEST(기본) / OLDEST, page는 0부터 시작",
            security = @SecurityRequirement(name = "bearerAuth"))
    @GetMapping
    public ApiResponse<PageResponse<ReservationResponse>> findBranchReservations(
            @PathVariable("branchId") Long branchId,
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(name = "sort", defaultValue = "LATEST") ReservationSortType sort,
            @RequestParam(name = "page", defaultValue = Pagination.DEFAULT_PAGE) int page,
            @RequestParam(name = "size", defaultValue = Pagination.DEFAULT_SIZE) int size) {

        Page<ReservationResponse> result = branchAdminReservationService
                .findBranchReservations(branchId, BranchActor.from(jwt), sort, page, size)
                .map(ReservationResponse::from);

        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.", PageResponse.from(result));
    }
}