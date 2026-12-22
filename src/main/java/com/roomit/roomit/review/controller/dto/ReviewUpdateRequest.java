package com.roomit.roomit.review.controller.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// 리뷰 수정 요청: 별점 + 내용을 통째로 바꿈
// (내용을 비워서 보내면 별점만 남는 리뷰가 됨)
public record ReviewUpdateRequest(
        @NotNull(message = "별점을 선택해주세요.")
        @Min(value = 1, message = "별점은 1점 이상이어야 합니다.")
        @Max(value = 5, message = "별점은 5점 이하여야 합니다.") Integer score,
        @Size(max = 500, message = "리뷰 내용은 500자 이내로 입력해주세요.") String comment
) {
}