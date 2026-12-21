package com.roomit.roomit.review.service.dto;

// 지점 리뷰 요약: 평균 별점, 리뷰 수 (리뷰가 없으면 평균은 null)
public record ReviewSummary(
        Double averageScore,
        Long reviewCount
) {
}