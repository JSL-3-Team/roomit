package com.roomit.roomit.reservation.controller;

import com.roomit.roomit.global.pagination.Pagination;
import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.global.response.PageResponse;
import com.roomit.roomit.reservation.controller.dto.ReservationResponse;
import com.roomit.roomit.reservation.service.ReservationService;
import com.roomit.roomit.reservation.service.ReservationSortType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "예약 관리 (관리자)", description = "관리자용 전체 예약 조회, 취소 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/reservations")
public class AdminReservationController {

    private final ReservationService reservationService;

    @Operation(summary = "전체 예약 목록 조회",
            description = "memberId를 넣으면 그 회원의 예약만, 비우면 전체. "
                    + "sort: LATEST(최신순, 기본) / OLDEST(오래된순), page는 0부터 시작",
            security = @SecurityRequirement(name = "bearerAuth"))
    @GetMapping
    public ApiResponse<PageResponse<ReservationResponse>> searchReservations(
            @RequestParam(name = "memberId", required = false) Long memberId, //required = false는 "회원 번호를 안 넣어도 된다"
            @RequestParam(name = "sort", defaultValue = "LATEST") ReservationSortType sort,
            @RequestParam(name = "page", defaultValue = Pagination.DEFAULT_PAGE) int page,
            @RequestParam(name = "size", defaultValue = Pagination.DEFAULT_SIZE) int size) {

        Page<ReservationResponse> result = reservationService
                .searchReservations(memberId, sort, page, size)
                .map(ReservationResponse::from);

        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.", PageResponse.from(result));
    }

    @Operation(summary = "예약 취소 (관리자)",
            description = "회원 상관없이 결제 대기 예약을 이용 시작 전까지 취소. "
                    + "결제가 완료된 예약은 결제 취소(환불)로 진행해야 함",
            security = @SecurityRequirement(name = "bearerAuth"))
    @PostMapping("/{id}/cancel")
    public ApiResponse<Void> cancel(@PathVariable("id") Long id) {
        reservationService.cancelByAdmin(id);
        return new ApiResponse<>(HttpStatus.OK, "예약이 취소되었습니다.", null);
    }
}