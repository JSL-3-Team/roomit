package com.roomit.roomit.reservation.service;

// 확정 예약 취소(cancel) 결과: 결제 쪽에서 환불을 끝낸 뒤 호출
public enum ReservationCancelResult {

    CANCELED,            // 이번에 취소됨
    ALREADY_CANCELED,    // 이미 취소돼 있었음 (같은 요청이 두 번 와도 성공으로 처리)
    INVALID_STATUS,      // 확정 상태가 아니라서 취소할 수 없음 (결제 대기, 만료, 이용 완료 등)
    NOT_FOUND;           // 예약이 없음

    // 성공으로 볼 결과인지
    public boolean isSuccess() {
        return this == CANCELED || this == ALREADY_CANCELED;
    }
}