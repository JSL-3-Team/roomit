package com.roomit.roomit.review.controller.dto;

import com.roomit.roomit.review.domain.Review;

import java.time.OffsetDateTime;

public record ReviewResponse(
        Long id,
        Long reservationId,
        Long branchId,
        int score,
        String comment,
        OffsetDateTime createdAt
) {

    public static ReviewResponse from(Review review) {
        return new ReviewResponse(
                review.getId(), review.getReservationId(), review.getBranchId(),
                review.getScore(), review.getComment(), review.getCreatedAt());
    }
}