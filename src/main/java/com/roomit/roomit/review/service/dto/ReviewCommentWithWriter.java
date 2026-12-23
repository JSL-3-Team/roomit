package com.roomit.roomit.review.service.dto;

import com.roomit.roomit.member.domain.MemberState;
import com.roomit.roomit.review.domain.ReviewComment;

// 댓글 목록용: 댓글 + 쓴 사람 이름 + 쓴 사람 상태를 한 번에 꺼냄
public record ReviewCommentWithWriter(
        ReviewComment comment,
        String writerName,
        MemberState writerState
) {
}