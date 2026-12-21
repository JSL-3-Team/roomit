package com.roomit.roomit.review.service.dto;

import com.roomit.roomit.member.domain.MemberState;
import com.roomit.roomit.review.domain.Review;

// 지점 리뷰 목록용: 리뷰 + 작성자 이름 + 작성자 상태를 한 번에 꺼냄
public record ReviewWithAuthor(
        Review review,
        String authorName,
        MemberState authorState
) {
}