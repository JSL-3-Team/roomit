package com.roomit.roomit.review.controller.dto;

import com.roomit.roomit.review.service.dto.ReviewSummary;

// 지점 리뷰 요약
public record ReviewSummaryResponse(
        double averageScore,   // 소수점 첫째 자리까지 (리뷰 없으면 0.0)
        long reviewCount
) {

    public static ReviewSummaryResponse from(ReviewSummary summary) {
        double average = summary.averageScore() == null ? 0.0 : summary.averageScore();
        double rounded = Math.round(average * 10) / 10.0;   // 4.666... → 4.7
        long count = summary.reviewCount() == null ? 0L : summary.reviewCount();
        return new ReviewSummaryResponse(rounded, count);
    }
}