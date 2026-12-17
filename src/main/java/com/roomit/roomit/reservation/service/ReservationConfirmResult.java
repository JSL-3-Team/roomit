package com.roomit.roomit.reservation.service;

// 예약 확정(confirm) 결과
// 결제 쪽에서 이 값을 보고 성공이 아니면 환불 처리
public enum ReservationConfirmResult {

    CONFIRMED,           // 이번에 확정됨
    ALREADY_CONFIRMED,   // 이미 확정돼 있었음 (같은 요청이 두 번 와도 성공으로 처리)
    EXPIRED,             // 결제 시간이 만료됨
    INVALID_STATUS,      // 취소 등 확정할 수 없는 상태
    NOT_FOUND;           // 예약이 없음

    // 성공으로 볼 결과인지 (이번에 확정됐거나, 이미 확정돼 있었으면 성공)
    public boolean isSuccess() {
        return this == CONFIRMED || this == ALREADY_CONFIRMED;
    }
}