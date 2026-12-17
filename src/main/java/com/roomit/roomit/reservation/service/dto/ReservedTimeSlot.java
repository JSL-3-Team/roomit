package com.roomit.roomit.reservation.service.dto;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

// 예약으로 막혀 있는 시간 구간 (시작~종료)
public record ReservedTimeSlot(
        OffsetDateTime startAt,
        OffsetDateTime endAt
) {

    private static final ZoneOffset KST = ZoneOffset.ofHours(9);

    // DB에서 꺼낸 시간을 한국 시간(+09:00)으로 바꿔서 담아요
    public ReservedTimeSlot {
        startAt = startAt.withOffsetSameInstant(KST);
        endAt = endAt.withOffsetSameInstant(KST);
    }
}