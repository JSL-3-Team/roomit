package com.roomit.roomit.review.controller.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// 댓글 작성·수정 요청 (내용만)
public record ReviewCommentRequest(
        @NotBlank(message = "댓글 내용을 입력해주세요.")
        @Size(max = 500, message = "댓글은 500자 이내로 입력해주세요.") String content
) {
}