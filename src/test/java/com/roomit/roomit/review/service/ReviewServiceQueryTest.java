package com.roomit.roomit.review.service;

import com.roomit.roomit.branch.repository.BranchDataAccess;
import com.roomit.roomit.member.domain.Member;
import com.roomit.roomit.member.domain.MemberState;
import com.roomit.roomit.member.repository.MemberRepository;
import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.repository.ReservationRepository;
import com.roomit.roomit.reservation.service.ReservationService;
import com.roomit.roomit.review.controller.dto.BranchReviewResponse;
import com.roomit.roomit.review.controller.dto.ReviewSummaryResponse;
import com.roomit.roomit.review.domain.Review;
import com.roomit.roomit.review.service.dto.ReviewSummary;
import com.roomit.roomit.review.service.dto.ReviewWithAuthor;
import com.roomit.roomit.space.repository.SpaceDataAccess;
import com.roomit.roomit.support.TestData;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

@SpringBootTest
@Transactional   // 테스트가 끝나면 DB 변경을 전부 되돌림
class ReviewServiceQueryTest {

    @Autowired
    private ReviewService reviewService;

    @Autowired
    private ReservationService reservationService;

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private SpaceDataAccess spaceDataAccess;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private BranchDataAccess branchDataAccess;

    private Long memberId;
    private Long otherMemberId;
    private Long spaceId;

    @BeforeEach
    void setUp() {
        memberId = TestData.saveMember(memberRepository);
        otherMemberId = TestData.saveMember(memberRepository);
        spaceId = TestData.saveSpace(branchDataAccess, spaceDataAccess).getId();
    }

    // ===== 내 리뷰 목록 =====

    @Test
    @DisplayName("내 리뷰 목록: 최신순, 지운 리뷰는 빠짐")
    void myReviewsLatestWithoutDeleted() {
        Long first = saveReview(5, "첫 번째");
        Long deleted = saveReview(4, "지울 리뷰");
        Long third = saveReview(3, "세 번째");
        reviewService.deleteMyReview(deleted, memberId);

        List<Long> ids = reviewService.findMyReviews(memberId, 0, 50)
                .map(Review::getId).getContent();

        assertThat(ids).doesNotContain(deleted);
        assertThat(ids).containsSubsequence(third, first);   // 세 번째가 첫 번째보다 앞
        assertThat(ids.getFirst()).isEqualTo(third);         // 방금 쓴 게 맨 앞
    }

    @Test
    @DisplayName("내 리뷰 목록: 다른 회원 목록에는 안 나옴")
    void myReviewsOnlyMine() {
        Long reviewId = saveReview(5, "내 리뷰");

        List<Long> otherIds = reviewService.findMyReviews(otherMemberId, 0, 50)
                .map(Review::getId).getContent();

        assertThat(otherIds).doesNotContain(reviewId);
    }

    @Test
    @DisplayName("내 리뷰 목록: size만큼 잘라서 주고 다음 페이지 여부 알려 줌")
    void myReviewsPaging() {
        saveReview(5, "1");
        saveReview(5, "2");
        saveReview(5, "3");

        Page<Review> page = reviewService.findMyReviews(memberId, 0, 2);

        assertThat(page.getContent()).hasSize(2);
        assertThat(page.hasNext()).isTrue();
    }

    // ===== 지점 리뷰 목록 =====

    @Test
    @DisplayName("지점 리뷰 목록: 최신순, 지운 리뷰 빠짐, 작성자 이름 가림")
    void branchReviewsLatestWithoutDeleted() {
        Long first = saveReview(5, "첫 번째");
        Long deleted = saveReview(1, "지울 리뷰");
        Long third = saveReview(4, "세 번째");
        reviewService.deleteMyReview(deleted, memberId);

        Page<ReviewWithAuthor> page = reviewService.findBranchReviews(branchId(), 0, 50);
        List<Long> ids = page.map(row -> row.review().getId()).getContent();

        assertThat(ids).doesNotContain(deleted);
        assertThat(ids.subList(0, 2)).containsExactly(third, first);   // 방금 쓴 2개가 맨 앞

        // 작성자 이름: 회원 이름 첫 글자 + **
        Member member = memberRepository.findById(memberId).orElseThrow();
        BranchReviewResponse top = BranchReviewResponse.from(page.getContent().getFirst(), memberId);
        assertThat(top.authorName()).isEqualTo(member.getName().strip().substring(0, 1) + "**");
        assertThat(top.mine()).isTrue();
    }

    @Test
    @DisplayName("지점 리뷰 목록: 다른 지점 번호로 조회하면 안 나옴")
    void branchReviewsOtherBranch() {
        Long reviewId = saveReview(5, "리뷰");

        List<Long> ids = reviewService.findBranchReviews(999_999_999L, 0, 50)
                .map(row -> row.review().getId()).getContent();

        assertThat(ids).doesNotContain(reviewId);
    }

    // ===== 지점 리뷰 요약 =====

    @Test
    @DisplayName("요약: 리뷰를 쓰면 개수가 늘고 평균에 반영됨")
    void summaryCountsNewReviews() {
        ReviewSummary before = reviewService.summarizeBranchReviews(branchId());
        long beforeCount = before.reviewCount();
        double beforeSum = before.averageScore() == null ? 0 : before.averageScore() * beforeCount;

        saveReview(5, "5점");
        saveReview(2, "2점");

        ReviewSummary after = reviewService.summarizeBranchReviews(branchId());
        assertThat(after.reviewCount()).isEqualTo(beforeCount + 2);
        assertThat(after.averageScore())
                .isCloseTo((beforeSum + 7) / (beforeCount + 2), within(0.0001));
    }

    @Test
    @DisplayName("요약: 지운 리뷰는 개수와 평균에서 빠짐")
    void summaryExcludesDeleted() {
        ReviewSummary before = reviewService.summarizeBranchReviews(branchId());
        Long reviewId = saveReview(1, "지울 리뷰");

        reviewService.deleteMyReview(reviewId, memberId);

        ReviewSummary after = reviewService.summarizeBranchReviews(branchId());
        assertThat(after.reviewCount()).isEqualTo(before.reviewCount());
        assertThat(after.averageScore()).isEqualTo(before.averageScore());
    }

    @Test
    @DisplayName("요약: 리뷰 없는 지점 -> 평균 0.0, 개수 0")
    void summaryEmptyBranch() {
        ReviewSummaryResponse response = ReviewSummaryResponse.from(
                reviewService.summarizeBranchReviews(999_999_999L));

        assertThat(response.averageScore()).isEqualTo(0.0);
        assertThat(response.reviewCount()).isZero();
    }

    @Test
    @DisplayName("요약 응답: 평균은 소수 첫째 자리까지 반올림")
    void summaryRounding() {
        ReviewSummaryResponse response = ReviewSummaryResponse.from(new ReviewSummary(4.666, 3L));

        assertThat(response.averageScore()).isEqualTo(4.7);
        assertThat(response.reviewCount()).isEqualTo(3L);
    }

    // ===== 응답: 이름 가리기, mine =====

    @Test
    @DisplayName("이름 가리기: 세 글자 -> 첫 글자 + **")
    void maskName() {
        assertThat(nameOf("홍길동", MemberState.ACTIVE)).isEqualTo("홍**");
    }

    @Test
    @DisplayName("이름 가리기: 외자도 첫 글자 + **")
    void maskSingleCharName() {
        assertThat(nameOf("홍", MemberState.ACTIVE)).isEqualTo("홍**");
    }

    @Test
    @DisplayName("이름 가리기: 탈퇴 회원 -> 탈퇴한 회원")
    void withdrawnName() {
        assertThat(nameOf("홍길동", MemberState.WITHDRAWN)).isEqualTo("탈퇴한 회원");
    }

    @Test
    @DisplayName("이름 가리기: 회원 정보가 없으면 -> 탈퇴한 회원")
    void missingName() {
        assertThat(nameOf(null, null)).isEqualTo("탈퇴한 회원");
    }

    @Test
    @DisplayName("mine: 다른 회원이 보면 false")
    void mineFalseForOthers() {
        ReviewWithAuthor row = new ReviewWithAuthor(
                Review.create(1L, 1L, memberId, 5, "리뷰"), "홍길동", MemberState.ACTIVE);

        assertThat(BranchReviewResponse.from(row, memberId).mine()).isTrue();
        assertThat(BranchReviewResponse.from(row, otherMemberId).mine()).isFalse();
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

    // 테스트용 공간의 지점 번호
    private Long branchId() {
        return spaceDataAccess.findById(spaceId).orElseThrow().getBranch().getId();
    }

    // 이름 가리기 결과만 보는 도우미 (DB 없이)
    private String nameOf(String name, MemberState state) {
        ReviewWithAuthor row = new ReviewWithAuthor(
                Review.create(1L, 1L, memberId, 5, "리뷰"), name, state);
        return BranchReviewResponse.from(row, memberId).authorName();
    }
}