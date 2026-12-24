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
class ReviewServiceUpdateTest {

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

    // ===== 성공 =====

    @Test
    @DisplayName("본인 리뷰 수정 -> 별점, 내용 바뀌고 수정 시각 기록")
    void updateMine() {
        Long reviewId = saveReview(2, "별로였어요");

        Review returned = reviewService.update(reviewId, memberId, 5, "  다시 가 보니 좋았어요  ");

        // 돌려받은 값
        assertThat(returned.getScore()).isEqualTo(5);
        assertThat(returned.getComment()).isEqualTo("다시 가 보니 좋았어요");   // 앞뒤 공백 제거

        // DB에 저장된 값
        Review saved = reload(reviewId);
        assertThat(saved.getScore()).isEqualTo(5);
        assertThat(saved.getComment()).isEqualTo("다시 가 보니 좋았어요");
        assertThat(saved.getUpdatedAt()).isAfterOrEqualTo(saved.getCreatedAt());
        assertThat(saved.getDeletedAt()).isNull();
    }

    @Test
    @DisplayName("내용을 비워서 수정 -> 별점만 남음 (내용 null)")
    void updateWithBlankComment() {
        Long reviewId = saveReview(3, "원래 내용");

        reviewService.update(reviewId, memberId, 4, "   ");

        Review saved = reload(reviewId);
        assertThat(saved.getScore()).isEqualTo(4);
        assertThat(saved.getComment()).isNull();
    }

    @Test
    @DisplayName("작성 4일 뒤 -> 아직 수정 가능")
    void updateWithinPeriod() {
        Long reviewId = saveReview(3, "원래 내용");
        setCreatedAt(reviewId, OffsetDateTime.now().minusDays(4));

        reviewService.update(reviewId, memberId, 1, "4일 뒤 수정");

        assertThat(reload(reviewId).getScore()).isEqualTo(1);
    }

    @Test
    @DisplayName("여러 번 수정 가능 (기간 안이면)")
    void updateTwice() {
        Long reviewId = saveReview(3, "처음");

        reviewService.update(reviewId, memberId, 4, "두 번째");
        reviewService.update(reviewId, memberId, 5, "세 번째");

        Review saved = reload(reviewId);
        assertThat(saved.getScore()).isEqualTo(5);
        assertThat(saved.getComment()).isEqualTo("세 번째");
    }

    // ===== 실패 =====

    @Test
    @DisplayName("작성 후 5일 지남 -> REVIEW_EDIT_PERIOD_PASSED, 내용 그대로")
    void updateAfterPeriod() {
        Long reviewId = saveReview(3, "원래 내용");
        setCreatedAt(reviewId, OffsetDateTime.now().minusDays(6));

        assertError(() -> reviewService.update(reviewId, memberId, 5, "너무 늦음"),
                ReviewErrorCode.REVIEW_EDIT_PERIOD_PASSED);

        Review saved = reload(reviewId);
        assertThat(saved.getScore()).isEqualTo(3);
        assertThat(saved.getComment()).isEqualTo("원래 내용");
    }

    @Test
    @DisplayName("남의 리뷰 수정 -> REVIEW_NOT_FOUND, 내용 그대로")
    void updateOthers() {
        Long reviewId = saveReview(3, "원래 내용");

        assertError(() -> reviewService.update(reviewId, otherMemberId, 1, "남의 리뷰"),
                ReviewErrorCode.REVIEW_NOT_FOUND);

        Review saved = reload(reviewId);
        assertThat(saved.getScore()).isEqualTo(3);
        assertThat(saved.getComment()).isEqualTo("원래 내용");
    }

    @Test
    @DisplayName("남의 리뷰 + 기간 지남 -> 기간 에러가 아니라 REVIEW_NOT_FOUND")
    void updateOthersAfterPeriod() {
        Long reviewId = saveReview(3, "원래 내용");
        setCreatedAt(reviewId, OffsetDateTime.now().minusDays(6));

        // 남의 리뷰는 기간 정보도 알려 주지 않음 (없는 것처럼)
        assertError(() -> reviewService.update(reviewId, otherMemberId, 1, "남의 리뷰"),
                ReviewErrorCode.REVIEW_NOT_FOUND);
    }

    @Test
    @DisplayName("없는 리뷰 수정 -> REVIEW_NOT_FOUND")
    void updateNotFound() {
        assertError(() -> reviewService.update(999_999_999L, memberId, 5, "없는 리뷰"),
                ReviewErrorCode.REVIEW_NOT_FOUND);
    }

    @Test
    @DisplayName("지운 리뷰 수정 -> REVIEW_NOT_FOUND")
    void updateDeleted() {
        Long reviewId = saveReview(3, "지울 리뷰");
        reviewService.deleteMyReview(reviewId, memberId);

        assertError(() -> reviewService.update(reviewId, memberId, 5, "지운 뒤 수정"),
                ReviewErrorCode.REVIEW_NOT_FOUND);
    }

    // ===== 도우미 =====

    // 어제 끝난 확정 예약에 리뷰 하나 작성
    private Long saveReview(int score, String comment) {
        Long reservationId = saveConfirmed(daysAgo(1));
        return reviewService.create(memberId, reservationId, score, comment).getId();
    }

    // n일 전 정각 시작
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

    // 리뷰 작성 시각을 과거로 바꾸기 (createdAt은 엔티티에서 못 바꿔서 SQL로 직접)
    private void setCreatedAt(Long reviewId, OffsetDateTime createdAt) {
        entityManager.createNativeQuery("update review set created_at = :createdAt where review_id = :id")
                .setParameter("createdAt", createdAt)
                .setParameter("id", reviewId)
                .executeUpdate();
        entityManager.clear();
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