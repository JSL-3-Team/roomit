package com.roomit.roomit.reservation.controller.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;

public record ReservationCreateRequest(
        @NotNull Long spaceId,
        @NotNull OffsetDateTime startAt,
        @NotNull OffsetDateTime endAt,
        @Min(1) int headcount,
        @Size(max = 255) String memo
) {
}