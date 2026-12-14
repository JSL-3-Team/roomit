package com.roomit.roomit.reservation.controller;

import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.reservation.controller.dto.ReservationCreateRequest;
import com.roomit.roomit.reservation.controller.dto.ReservationResponse;
import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.service.ReservationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/reservations")
public class ReservationController {

    private final ReservationService reservationService;

    @PostMapping
    public ResponseEntity<ApiResponse<ReservationResponse>> create(
            @Valid @RequestBody ReservationCreateRequest request) {

        Long memberId = 1L;  // TODO: 로그인 기능이 붙으면 인증 정보에서 가져오기

        Reservation saved = reservationService.create(
                memberId, request.spaceId(), request.startAt(), request.endAt(),
                request.headcount(), request.memo());

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(HttpStatus.CREATED, "예약이 생성되었습니다.",
                        ReservationResponse.from(saved)));
    }
}