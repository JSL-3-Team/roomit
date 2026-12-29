package com.roomit.roomit.review.controller.dto;

import com.roomit.roomit.member.domain.MemberState;
import com.roomit.roomit.review.domain.Review;
import com.roomit.roomit.review.service.dto.ReviewWithAuthor;

import java.time.OffsetDateTime;
import java.util.List;

// 지점 리뷰 목록 한 줄
// - 회원 번호는 안 내보냄 (대신 이름 가리기 + 내 리뷰인지)
public record BranchReviewResponse(
        Long id,
        int score,
        String comment,
        OffsetDateTime createdAt,
        String authorName,   // "홍**" / "탈퇴한 회원"
        boolean mine,        // 로그인한 사람이 쓴 리뷰인지 (삭제 버튼 보여 줄 때 사용)
        List<String> imageUrls   // 리뷰 사진 주소 (없으면 빈 목록)
) {

    private static final String WITHDRAWN_NAME = "탈퇴한 회원";
    private static final String MASK = "**";

    public static BranchReviewResponse from(ReviewWithAuthor row, Long currentMemberId) {
        return from(row, currentMemberId, List.of());
    }

    public static BranchReviewResponse from(ReviewWithAuthor row, Long currentMemberId,
                                            List<String> imageUrls) {
        Review review = row.review();
        return new BranchReviewResponse(
                review.getId(),
                review.getScore(),
                review.getComment(),
                review.getCreatedAt(),
                displayName(row.authorName(), row.authorState()),
                review.getMemberId().equals(currentMemberId),
                imageUrls);
    }

    // 이름 가리기: 첫 글자 + "**" (외자도 똑같이 "홍**")
    // 탈퇴했거나 회원 정보가 없으면 "탈퇴한 회원"
    static String displayName(String name, MemberState state) {
        if (state == MemberState.WITHDRAWN || name == null || name.isBlank()) {
            return WITHDRAWN_NAME;
        }
        String trimmed = name.strip();
        int firstCharEnd = trimmed.offsetByCodePoints(0, 1);
        return trimmed.substring(0, firstCharEnd) + MASK;
    }
}