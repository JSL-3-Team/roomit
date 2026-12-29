package com.roomit.roomit.review.controller.dto;

import com.roomit.roomit.review.domain.Review;

import java.time.OffsetDateTime;
import java.util.List;

public record ReviewResponse(
        Long id,
        Long reservationId,
        Long branchId,
        int score,
        String comment,
        OffsetDateTime createdAt,
        List<String> imageUrls   // 리뷰 사진 주소 (없으면 빈 목록)
) {

    // 작성 직후처럼 사진이 없는 경우
    public static ReviewResponse from(Review review) {
        return from(review, List.of());
    }

    public static ReviewResponse from(Review review, List<String> imageUrls) {
        return new ReviewResponse(
                review.getId(), review.getReservationId(), review.getBranchId(),
                review.getScore(), review.getComment(), review.getCreatedAt(), imageUrls);
    }
}