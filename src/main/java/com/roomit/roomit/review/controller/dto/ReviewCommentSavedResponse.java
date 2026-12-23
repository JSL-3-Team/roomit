package com.roomit.roomit.review.controller.dto;

import com.roomit.roomit.review.domain.ReviewComment;

import java.time.OffsetDateTime;

// 댓글 작성·수정 결과 (작성자 표시는 목록 조회에서)
public record ReviewCommentSavedResponse(
        Long id,
        String content,
        OffsetDateTime createdAt
) {

    public static ReviewCommentSavedResponse from(ReviewComment comment) {
        return new ReviewCommentSavedResponse(
                comment.getId(), comment.getContent(), comment.getCreatedAt());
    }
}