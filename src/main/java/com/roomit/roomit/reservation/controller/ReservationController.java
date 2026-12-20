package com.roomit.roomit.reservation.controller;

import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.global.pagination.Pagination;
import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.global.response.PageResponse;
import com.roomit.roomit.member.exception.MemberErrorCode;
import com.roomit.roomit.reservation.controller.dto.ReservationCreateRequest;
import com.roomit.roomit.reservation.controller.dto.ReservationResponse;
import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.service.ReservationService;
import com.roomit.roomit.reservation.service.ReservationSortType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "예약", description = "예약 생성, 조회, 취소 API (로그인한 회원)")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/user/reservations")
public class ReservationController {

    private final ReservationService reservationService;

    @Operation(summary = "예약 생성",
            description = "정각 단위로만 예약 가능, 결제 대기 상태로 생성되며 10분 안에 결제해야 함",
            security = @SecurityRequirement(name = "bearerAuth"))
    @PostMapping
    public ResponseEntity<ApiResponse<ReservationResponse>> create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ReservationCreateRequest request) {

        Reservation saved = reservationService.create(
                currentMemberId(jwt), request.spaceId(), request.startAt(), request.endAt(),
                request.headcount(), request.memo());

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(HttpStatus.CREATED, "예약이 생성되었습니다.",
                        ReservationResponse.from(saved)));
    }

    @Operation(summary = "내 예약 목록 조회",
            description = "sort: LATEST(최신순, 기본) / OLDEST(오래된순), page는 0부터 시작",
            security = @SecurityRequirement(name = "bearerAuth"))
    @GetMapping
    public ApiResponse<PageResponse<ReservationResponse>> findMyReservations(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(name = "sort", defaultValue = "LATEST") ReservationSortType sort,
            @RequestParam(name = "page", defaultValue = Pagination.DEFAULT_PAGE) int page,
            @RequestParam(name = "size", defaultValue = Pagination.DEFAULT_SIZE) int size) {

        Page<ReservationResponse> result = reservationService
                .findMyReservations(currentMemberId(jwt), sort, page, size)
                .map(ReservationResponse::from);

        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.", PageResponse.from(result));
    }

    @Operation(summary = "내 예약 상세 조회",
            description = "본인 예약만 조회 가능 (다른 회원의 예약이면 404)",
            security = @SecurityRequirement(name = "bearerAuth"))
    @GetMapping("/{id}")
    public ApiResponse<ReservationResponse> findMyReservation(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") Long id) {

        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.",
                ReservationResponse.from(reservationService.findMyReservation(id, currentMemberId(jwt))));
    }

    @Operation(summary = "내 예약 취소",
            description = "본인의 결제 대기 예약만, 이용 시작 전까지 취소 가능. "
                    + "결제가 완료된 예약은 결제 취소(환불)로 진행해야 함",
            security = @SecurityRequirement(name = "bearerAuth"))
    @PostMapping("/{id}/cancel")
    public ApiResponse<Void> cancel(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") Long id) {

        reservationService.cancelMyReservation(id, currentMemberId(jwt));
        return new ApiResponse<>(HttpStatus.OK, "예약이 취소되었습니다.", null);
    }

    // 토큰에서 로그인한 회원 번호 꺼내기 (MemberController.me()와 같은 방식)
    private Long currentMemberId(Jwt jwt) {
        if (jwt == null) {
            throw new BusinessException(MemberErrorCode.AUTHENTICATION_REQUIRED);
        }
        return Long.parseLong(jwt.getSubject());
    }
}