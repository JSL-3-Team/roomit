package com.roomit.roomit.reservation.controller.dto;

import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.domain.ReservationStatus;

import java.time.OffsetDateTime;

public record ReservationResponse(
        Long id,
        Long memberId,
        Long spaceId,
        OffsetDateTime startAt,
        OffsetDateTime endAt,
        int headcount,
        String memo,
        ReservationStatus status,
        OffsetDateTime expiresAt,
        long pricePerHour,
        long totalPrice
) {

    public static ReservationResponse from(Reservation r) {
        return new ReservationResponse(
                r.getId(), r.getMemberId(), r.getSpaceId(), r.getStartAt(), r.getEndAt(),
                r.getHeadcount(), r.getMemo(), r.getStatus(), r.getExpiresAt(),
                r.getPricePerHour(), r.getTotalPrice());
    }
}