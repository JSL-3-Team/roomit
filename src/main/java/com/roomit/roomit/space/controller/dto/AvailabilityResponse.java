package com.roomit.roomit.space.controller.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;

// 공간 상세 화면의 이용 시간 영역에 보여줄 정보.
public record AvailabilityResponse(
        // 영업하지 않는 날이면 true.
        boolean closed,
        // 영업 시작 시각. 영업하지 않는 날에는 null.
        @JsonFormat(pattern = "HH:mm") LocalTime openTime,
        // 영업 종료 시각. 영업하지 않는 날에는 null.
        @JsonFormat(pattern = "HH:mm") LocalTime closeTime,
        // 다른 예약 때문에 선택할 수 없는 시간들.
        List<OccupiedTime> occupied
) {
    // 예약 한 건의 시간. 결제 대기 중이면 expiresAt에 결제 만료 시각이 들어감.
    public record OccupiedTime(OffsetDateTime startAt, OffsetDateTime endAt, OffsetDateTime expiresAt) {}
}
