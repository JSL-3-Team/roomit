package com.roomit.roomit.review.service;

import com.roomit.roomit.branch.repository.BranchDataAccess;
import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.member.repository.MemberRepository;
import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.repository.ReservationRepository;
import com.roomit.roomit.reservation.service.ReservationService;
import com.roomit.roomit.review.domain.Review;
import com.roomit.roomit.review.exception.ReviewErrorCode;
import com.roomit.roomit.review.repository.ReviewRepository;
import com.roomit.roomit.space.repository.SpaceDataAccess;
import com.roomit.roomit.support.TestData;
import jakarta.persistence.EntityManager;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional   // 테스트가 끝나면 DB 변경을 전부 되돌림
class ReviewServiceDeleteTest {

    @Autowired
    private ReviewService reviewService;

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private ReservationService reservationService;

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private BranchDataAccess branchDataAccess;

    @Autowired
    private SpaceDataAccess spaceDataAccess;

    private Long memberId;
    private Long otherMemberId;
    private Long spaceId;

    @BeforeEach
    void setUp() {
        memberId = TestData.saveMember(memberRepository);
        otherMemberId = TestData.saveMember(memberRepository);
        spaceId = TestData.saveSpace(branchDataAccess, spaceDataAccess).getId();
    }

    // ===== 본인 삭제 =====

    @Test
    @DisplayName("본인 리뷰 삭제 -> 삭제 시각, 수정 시각 기록 (행은 남아 있음)")
    void deleteMine() {
        Long reviewId = saveReview();

        reviewService.deleteMyReview(reviewId, memberId);

        Review review = reload(reviewId);
        assertThat(review.getDeletedAt()).isNotNull();
        assertThat(review.getUpdatedAt()).isEqualTo(review.getDeletedAt());
    }

    @Test
    @DisplayName("남의 리뷰 삭제 -> REVIEW_NOT_FOUND, 리뷰는 그대로")
    void deleteOthers() {
        Long reviewId = saveReview();

        assertError(() -> reviewService.deleteMyReview(reviewId, otherMemberId),
                ReviewErrorCode.REVIEW_NOT_FOUND);
        assertThat(reload(reviewId).getDeletedAt()).isNull();
    }

    @Test
    @DisplayName("없는 리뷰 삭제 -> REVIEW_NOT_FOUND")
    void deleteNotFound() {
        assertError(() -> reviewService.deleteMyReview(999_999_999L, memberId),
                ReviewErrorCode.REVIEW_NOT_FOUND);
    }

    @Test
    @DisplayName("이미 지운 리뷰 다시 삭제 -> REVIEW_NOT_FOUND")
    void deleteTwice() {
        Long reviewId = saveReview();
        reviewService.deleteMyReview(reviewId, memberId);

        assertError(() -> reviewService.deleteMyReview(reviewId, memberId),
                ReviewErrorCode.REVIEW_NOT_FOUND);
    }

    @Test
    @DisplayName("리뷰를 지운 예약에 다시 작성 -> REVIEW_ALREADY_EXISTS")
    void cannotRewriteAfterDelete() {
        Long reservationId = saveConfirmed(daysAgo(1));
        Long reviewId = reviewService.create(memberId, reservationId, 5, "첫 리뷰").getId();
        reviewService.deleteMyReview(reviewId, memberId);

        assertError(() -> reviewService.create(memberId, reservationId, 5, "다시 쓰기"),
                ReviewErrorCode.REVIEW_ALREADY_EXISTS);
    }

    // ===== 관리자 삭제 =====

    @Test
    @DisplayName("관리자: 누구 리뷰든 삭제 가능")
    void deleteByAdmin() {
        Long reviewId = saveReview();

        reviewService.deleteByAdmin(reviewId);

        assertThat(reload(reviewId).getDeletedAt()).isNotNull();
    }

    @Test
    @DisplayName("관리자: 이미 지운 리뷰 -> REVIEW_NOT_FOUND")
    void deleteByAdminTwice() {
        Long reviewId = saveReview();
        reviewService.deleteMyReview(reviewId, memberId);

        assertError(() -> reviewService.deleteByAdmin(reviewId),
                ReviewErrorCode.REVIEW_NOT_FOUND);
    }

    @Test
    @DisplayName("관리자: 없는 리뷰 -> REVIEW_NOT_FOUND")
    void deleteByAdminNotFound() {
        assertError(() -> reviewService.deleteByAdmin(999_999_999L),
                ReviewErrorCode.REVIEW_NOT_FOUND);
    }

    // ===== 댓글 같이 삭제 =====

    @Test
    @DisplayName("본인 삭제 -> 그 리뷰의 댓글도 삭제, 다른 리뷰 댓글은 그대로")
    void deleteMineAlsoDeletesComments() {
        Long reviewId = saveReview();
        Long otherReviewId = saveReview();
        insertComment(reviewId, memberId, "댓글 1");
        insertComment(reviewId, memberId, "댓글 2");
        insertComment(otherReviewId, memberId, "다른 리뷰 댓글");

        reviewService.deleteMyReview(reviewId, memberId);

        assertThat(aliveCommentCount(reviewId)).isZero();
        assertThat(aliveCommentCount(otherReviewId)).isEqualTo(1);
    }

    @Test
    @DisplayName("관리자 삭제 -> 그 리뷰의 댓글도 삭제")
    void deleteByAdminAlsoDeletesComments() {
        Long reviewId = saveReview();
        insertComment(reviewId, memberId, "댓글 1");
        insertComment(reviewId, memberId, "댓글 2");

        reviewService.deleteByAdmin(reviewId);

        assertThat(aliveCommentCount(reviewId)).isZero();
    }

    @Test
    @DisplayName("남의 리뷰 삭제 실패 -> 댓글도 그대로")
    void failedDeleteKeepsComments() {
        Long reviewId = saveReview();
        insertComment(reviewId, memberId, "댓글");

        assertError(() -> reviewService.deleteMyReview(reviewId, otherMemberId),
                ReviewErrorCode.REVIEW_NOT_FOUND);
        assertThat(aliveCommentCount(reviewId)).isEqualTo(1);
    }

    // ===== 도우미 =====

    // 어제 끝난 확정 예약에 리뷰 하나 작성
    private Long saveReview() {
        Long reservationId = saveConfirmed(daysAgo(1));
        return reviewService.create(memberId, reservationId, 5, "삭제 테스트").getId();
    }

    // n일 전 정각 시작 (음수면 n일 뒤)
    private OffsetDateTime daysAgo(int days) {
        return OffsetDateTime.now(ZoneId.of("Asia/Seoul"))
                .minusDays(days).truncatedTo(ChronoUnit.HOURS);
    }

    // 확정 예약 저장 (결제 대기로 만든 뒤 confirm)
    private Long saveConfirmed(OffsetDateTime startAt) {
        Reservation saved = reservationRepository.save(Reservation.createPending(
                memberId, spaceId, startAt, startAt.plusHours(1), 2, "review 테스트", 10000L, 10000L));
        reservationService.confirm(saved.getId());
        // confirm은 JPA 메모장을 안 비우므로 DB에서 다시 읽도록 비워 줌
        entityManager.clear();
        return saved.getId();
    }

    // 댓글 엔티티가 아직 없어서 SQL로 직접 넣음 (6단계에서 엔티티로 바꿀 예정)
    private void insertComment(Long reviewId, Long memberId, String content) {
        entityManager.createNativeQuery("""
                        insert into review_comment (review_id, member_id, content)
                        values (:reviewId, :memberId, :content)
                        """)
                .setParameter("reviewId", reviewId)
                .setParameter("memberId", memberId)
                .setParameter("content", content)
                .executeUpdate();
    }

    // 그 리뷰의 삭제 안 된 댓글 수
    private long aliveCommentCount(Long reviewId) {
        Number count = (Number) entityManager.createNativeQuery("""
                        select count(*) from review_comment
                        where review_id = :reviewId and deleted_at is null
                        """)
                .setParameter("reviewId", reviewId)
                .getSingleResult();
        return count.longValue();
    }

    // DB에서 다시 읽기 (JPA 메모장을 비우고 읽음)
    private Review reload(Long id) {
        entityManager.clear();
        return reviewRepository.findById(id).orElseThrow();
    }

    // 지정한 에러코드의 BusinessException이 나는지 확인
    private void assertError(ThrowingCallable call, ReviewErrorCode errorCode) {
        assertThatThrownBy(call)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(errorCode);
    }
}