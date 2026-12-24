package com.roomit.roomit.review.controller.dto;

import com.roomit.roomit.review.domain.ReviewComment;
import com.roomit.roomit.review.service.dto.ReviewCommentList;
import com.roomit.roomit.review.service.dto.ReviewCommentWithWriter;

import java.time.OffsetDateTime;
import java.util.List;

// 댓글 목록 한 줄
// - 회원 번호는 안 내보냄 (대신 작성자 표시 + 내 댓글인지)
public record ReviewCommentResponse(
        Long id,
        String content,
        WriterType writerType,   // AUTHOR(리뷰 글쓴이) / BRANCH_ADMIN(지점 관리자)
        String writerName,       // 글쓴이: "홍**", 지점 관리자: 지점 이름
        boolean mine,            // 로그인한 사람이 쓴 댓글인지 (수정·삭제 버튼용)
        OffsetDateTime createdAt
) {

    public enum WriterType {
        AUTHOR, BRANCH_ADMIN
    }

    // 서비스가 준 목록을 응답 목록으로 바꾸기
    public static List<ReviewCommentResponse> listOf(ReviewCommentList list, Long currentMemberId) {
        return list.comments().stream()
                .map(row -> from(row, list.reviewAuthorId(), list.branchName(), currentMemberId))
                .toList();
    }

    private static ReviewCommentResponse from(ReviewCommentWithWriter row, Long reviewAuthorId,
                                              String branchName, Long currentMemberId) {
        ReviewComment comment = row.comment();
        boolean byAuthor = comment.getMemberId().equals(reviewAuthorId);

        return new ReviewCommentResponse(
                comment.getId(),
                comment.getContent(),
                byAuthor ? WriterType.AUTHOR : WriterType.BRANCH_ADMIN,
                byAuthor
                        ? BranchReviewResponse.displayName(row.writerName(), row.writerState())
                        : branchName,
                comment.getMemberId().equals(currentMemberId),
                comment.getCreatedAt());
    }
}