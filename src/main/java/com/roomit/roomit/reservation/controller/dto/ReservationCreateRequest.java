package com.roomit.roomit.reservation.controller.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;

public record ReservationCreateRequest(
        @NotNull(message = "예약할 스터디룸을 선택해주세요.") Long spaceId,
        @NotNull(message = "이용 시작 시간을 입력해주세요.") OffsetDateTime startAt,
        @NotNull(message = "이용 종료 시간을 입력해주세요.") OffsetDateTime endAt,
        @Min(value = 1, message = "이용 인원은 1명 이상이어야 합니다.") int headcount,
        @Size(max = 255, message = "요청사항은 255자 이내로 입력해주세요.") String memo
) {
}