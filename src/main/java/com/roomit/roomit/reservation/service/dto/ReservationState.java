package com.roomit.roomit.reservation.service.dto;

import com.roomit.roomit.reservation.domain.ReservationStatus;

import java.time.OffsetDateTime;
// 예약의 현재 상태만 DB에서 바로 읽어 올 때 사용 (확정·취소 실패 이유 판단용)
// 엔티티 전체를 다시 불러오지 않아서, JPA에 남아 있는 예전 값이 섞이지 않음
public record ReservationState(ReservationStatus status, OffsetDateTime expiresAt) {
}