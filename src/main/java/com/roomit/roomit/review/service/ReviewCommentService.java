package com.roomit.roomit.review.service;

import com.roomit.roomit.branch.domain.Branch;
import com.roomit.roomit.branch.repository.BranchDataAccess;
import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.review.domain.Review;
import com.roomit.roomit.review.domain.ReviewComment;
import com.roomit.roomit.review.exception.ReviewErrorCode;
import com.roomit.roomit.review.repository.ReviewCommentRepository;
import com.roomit.roomit.review.repository.ReviewRepository;
import com.roomit.roomit.review.service.dto.ReviewCommentList;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReviewCommentService {

    // 리뷰 글쓴이가 한 리뷰에 남길 수 있는 댓글 수 (도배 방지)
    private static final int MAX_AUTHOR_COMMENTS = 3;

    private final ReviewCommentRepository reviewCommentRepository;
    private final ReviewRepository reviewRepository;
    private final BranchDataAccess branchDataAccess;

    // ===== 작성 =====

    // 댓글 작성: 리뷰 글쓴이 또는 그 리뷰 지점의 관리자만
    @Transactional
    public ReviewComment create(Long reviewId, Long memberId, String content) {
        // 1. 살아 있는 리뷰인지 확인하면서 잠금 (없거나 지워졌으면 404)
        Review review = reviewCommentRepository.findReviewForComment(reviewId)
                .orElseThrow(() -> new BusinessException(ReviewErrorCode.REVIEW_NOT_FOUND));

        // 2. 리뷰의 지점 → 그 지점 관리자 번호
        Branch branch = findBranch(review);

        // 3. 권한 확인: 리뷰 글쓴이이거나, 이 지점 관리자여야 함
        boolean isReviewAuthor = memberId.equals(review.getMemberId());
        boolean isBranchAdmin = memberId.equals(branch.getBranchAdminMemberId());
        if (!isReviewAuthor && !isBranchAdmin) {
            throw new BusinessException(ReviewErrorCode.COMMENT_NOT_ALLOWED);
        }

        // 4. 지점 관리자가 아니면 3개까지만
        if (!isBranchAdmin && reviewCommentRepository
                .countByReviewIdAndMemberIdAndDeletedAtIsNull(reviewId, memberId) >= MAX_AUTHOR_COMMENTS) {
            throw new BusinessException(ReviewErrorCode.COMMENT_LIMIT_EXCEEDED);
        }

        // 5. 저장 (앞뒤 공백 제거)
        return reviewCommentRepository.saveAndFlush(
                ReviewComment.create(reviewId, memberId, content.strip()));
    }

    // ===== 조회 =====

    // 리뷰의 댓글 목록 (삭제 제외, 오래된 순) + 작성자 표시에 필요한 정보
    // 로그인한 회원이면 누구나 볼 수 있음
    public ReviewCommentList findComments(Long reviewId) {
        Review review = findActiveReview(reviewId);
        Branch branch = findBranch(review);

        return new ReviewCommentList(
                review.getMemberId(),
                branch.getName(),
                reviewCommentRepository.findAllWithWriter(reviewId));
    }

    // ===== 수정 =====

    // 내 댓글 수정 (기간 제한 없음)
    // 없거나 / 남의 댓글이거나 / 지운 댓글이면 404
    @Transactional
    public ReviewComment update(Long commentId, Long memberId, String content) {
        int updated = reviewCommentRepository.updateMine(
                commentId, memberId, content.strip(), OffsetDateTime.now());
        if (updated == 0) {
            throw new BusinessException(ReviewErrorCode.COMMENT_NOT_FOUND);
        }

        // 바뀐 내용으로 다시 읽어서 돌려줌 (수정 쿼리가 JPA 메모장을 비워서 DB에서 새로 읽음)
        return reviewCommentRepository.findById(commentId)
                .orElseThrow(() -> new BusinessException(ReviewErrorCode.COMMENT_NOT_FOUND));
    }

    // ===== 삭제 =====

    // 내 댓글 삭제 (소프트 삭제)
    @Transactional
    public void deleteMyComment(Long commentId, Long memberId) {
        int updated = reviewCommentRepository.softDeleteMine(commentId, memberId, OffsetDateTime.now());
        if (updated == 0) {
            throw new BusinessException(ReviewErrorCode.COMMENT_NOT_FOUND);
        }
    }

    // 관리자 댓글 삭제 (누가 쓴 댓글이든)
    @Transactional
    public void deleteByAdmin(Long commentId) {
        int updated = reviewCommentRepository.softDelete(commentId, OffsetDateTime.now());
        if (updated == 0) {
            throw new BusinessException(ReviewErrorCode.COMMENT_NOT_FOUND);
        }
    }

    // ===== 도우미 =====

    // 살아 있는 리뷰 (없거나 지워졌으면 404)
    private Review findActiveReview(Long reviewId) {
        return reviewRepository.findByIdAndDeletedAtIsNull(reviewId)
                .orElseThrow(() -> new BusinessException(ReviewErrorCode.REVIEW_NOT_FOUND));
    }

    // 리뷰의 지점 (지점이 나중에 삭제됐어도 리뷰·댓글은 그대로 보이게 삭제 여부는 안 봄)
    private Branch findBranch(Review review) {
        return branchDataAccess.findById(review.getBranchId())
                .orElseThrow(() -> new BusinessException(ReviewErrorCode.REVIEW_NOT_FOUND));
    }
}