package com.roomit.roomit.review.service;

import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.global.pagination.Pagination;
import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.domain.ReservationStatus;
import com.roomit.roomit.reservation.repository.ReservationRepository;
import com.roomit.roomit.review.domain.Review;
import com.roomit.roomit.review.exception.ReviewErrorCode;
import com.roomit.roomit.review.repository.ReviewRepository;
import com.roomit.roomit.review.service.dto.ReviewSummary;
import com.roomit.roomit.review.service.dto.ReviewWithAuthor;
import com.roomit.roomit.space.domain.Space;
import com.roomit.roomit.space.repository.SpaceDataAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReviewService {

    // 이용 종료 후 리뷰를 쓸 수 있는 기간
    private static final int REVIEW_PERIOD_DAYS = 5;

    // 리뷰 작성 후 수정할 수 있는 기간
    private static final int EDIT_PERIOD_DAYS = 5;

    // 최신순 (같은 시각이면 나중에 쓴 것 먼저)
    private static final Sort LATEST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    private final ReviewRepository reviewRepository;
    private final ReservationRepository reservationRepository;
    private final SpaceDataAccess spaceDataAccess;

    // ===== 작성 =====

    @Transactional
    public Review create(Long memberId, Long reservationId, int score, String comment) {

        OffsetDateTime now = OffsetDateTime.now();

        // 1. 예약 조회: 없거나 남의 예약이면 404
        Reservation reservation = reservationRepository.findById(reservationId)
                .filter(r -> r.getMemberId().equals(memberId))
                .orElseThrow(() -> new BusinessException(ReviewErrorCode.RESERVATION_NOT_FOUND));

        // 2. 이용이 끝난 예약인지
        validateFinished(reservation, now);

        // 3. 작성 기간(이용 종료 후 5일) 안인지
        if (now.isAfter(reservation.getEndAt().plusDays(REVIEW_PERIOD_DAYS))) {
            throw new BusinessException(ReviewErrorCode.REVIEW_PERIOD_PASSED);
        }

        // 4. 이미 리뷰를 쓴 예약인지 (지운 리뷰 포함)
        if (reviewRepository.existsByReservationId(reservationId)) {
            throw new BusinessException(ReviewErrorCode.REVIEW_ALREADY_EXISTS);
        }

        // 5. 지점 번호: 예약 → 공간 → 지점
        //    이용이 끝난 뒤 공간이 삭제됐어도 리뷰는 쓸 수 있게 삭제 여부는 안 봄
        Space space = spaceDataAccess.findById(reservation.getSpaceId())
                .orElseThrow(() -> new BusinessException(ReviewErrorCode.RESERVATION_NOT_FOUND));
        Long branchId = space.getBranch().getId();

        // 6. 저장
        //    동시에 두 번 눌러서 4번 검사를 둘 다 통과해도
        //    DB의 UNIQUE(reservation_id)가 하나만 남기고 막아 줌
        try {
            return reviewRepository.saveAndFlush(
                    Review.create(reservationId, branchId, memberId, score, normalize(comment)));
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ReviewErrorCode.REVIEW_ALREADY_EXISTS);
        }
    }

    // ===== 수정 =====

    // 본인 리뷰 수정 (별점 + 내용), 작성 후 5일 안에만
    // - 없거나 / 남의 리뷰거나 / 지운 리뷰면 404
    // - 기간이 지났으면 REVIEW_EDIT_PERIOD_PASSED
    @Transactional
    public Review update(Long reviewId, Long memberId, int score, String comment) {
        OffsetDateTime now = OffsetDateTime.now();
        OffsetDateTime editableFrom = now.minusDays(EDIT_PERIOD_DAYS);

        int updated = reviewRepository.updateMine(
                reviewId, memberId, score, normalize(comment), now, editableFrom);

        if (updated == 0) {
            // 실패 이유 확인: 내 살아 있는 리뷰가 아니면 404, 맞으면 기간이 지난 것
            reviewRepository.findByIdAndDeletedAtIsNull(reviewId)
                    .filter(r -> r.getMemberId().equals(memberId))
                    .orElseThrow(() -> new BusinessException(ReviewErrorCode.REVIEW_NOT_FOUND));
            throw new BusinessException(ReviewErrorCode.REVIEW_EDIT_PERIOD_PASSED);
        }

        // 바뀐 내용으로 다시 읽어서 돌려줌 (수정 쿼리가 JPA 메모장을 비워서 DB에서 새로 읽음)
        return reviewRepository.findById(reviewId)
                .orElseThrow(() -> new BusinessException(ReviewErrorCode.REVIEW_NOT_FOUND));
    }

    // ===== 조회 =====

    // 내 리뷰 목록 (삭제 제외, 최신순)
    public Page<Review> findMyReviews(Long memberId, int page, int size) {
        return reviewRepository.findByMemberIdAndDeletedAtIsNull(
                memberId, Pagination.pageable(page, size, LATEST));
    }

    // 지점 리뷰 목록 (삭제 제외, 최신순)
    // 정렬은 쿼리 안에 넣어 둬서 여기서는 정렬 없이 넘김
    public Page<ReviewWithAuthor> findBranchReviews(Long branchId, int page, int size) {
        return reviewRepository.findBranchReviews(
                branchId, Pagination.pageable(page, size, Sort.unsorted()));
    }

    // 지점 리뷰 요약 (평균 별점, 리뷰 수)
    public ReviewSummary summarizeBranchReviews(Long branchId) {
        return reviewRepository.summarizeByBranchId(branchId);
    }

    // ===== 삭제 =====

    // 본인 리뷰 삭제 (소프트 삭제, 댓글도 같이)
    // 없거나 / 남의 리뷰거나 / 이미 지운 리뷰면 404
    @Transactional
    public void deleteMyReview(Long reviewId, Long memberId) {
        OffsetDateTime now = OffsetDateTime.now();

        int updated = reviewRepository.softDeleteMine(reviewId, memberId, now);
        if (updated == 0) {
            throw new BusinessException(ReviewErrorCode.REVIEW_NOT_FOUND);
        }

        reviewRepository.softDeleteCommentsByReviewId(reviewId, now);
    }

    // 관리자 리뷰 삭제 (누구 리뷰든, 댓글도 같이)
    // 없거나 / 이미 지운 리뷰면 404
    @Transactional
    public void deleteByAdmin(Long reviewId) {
        OffsetDateTime now = OffsetDateTime.now();

        int updated = reviewRepository.softDelete(reviewId, now);
        if (updated == 0) {
            throw new BusinessException(ReviewErrorCode.REVIEW_NOT_FOUND);
        }

        reviewRepository.softDeleteCommentsByReviewId(reviewId, now);
    }

    // ===== 도우미 =====

    // 이용 완료(COMPLETED)이거나,
    // 확정(CONFIRMED)인데 종료 시간이 지난 예약 (이용 완료 스케줄러가 10분마다라 아직 안 바뀐 경우)
    private void validateFinished(Reservation reservation, OffsetDateTime now) {
        ReservationStatus status = reservation.getStatus();

        boolean completed = status == ReservationStatus.COMPLETED;
        boolean confirmedAndEnded = status == ReservationStatus.CONFIRMED
                && !reservation.getEndAt().isAfter(now);

        if (!completed && !confirmedAndEnded) {
            throw new BusinessException(ReviewErrorCode.REVIEW_NOT_ALLOWED);
        }
    }

    // 내용 앞뒤 공백 제거, 비어 있으면 null (별점만 남긴 리뷰)
    private String normalize(String comment) {
        if (comment == null || comment.isBlank()) {
            return null;
        }
        return comment.strip();
    }
}