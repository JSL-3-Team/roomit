package com.roomit.roomit.review.service;

import com.roomit.roomit.branch.repository.BranchDataAccess;
import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.member.repository.MemberRepository;
import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.repository.ReservationRepository;
import com.roomit.roomit.reservation.service.ReservationService;
import com.roomit.roomit.review.domain.Review;
import com.roomit.roomit.review.exception.ReviewErrorCode;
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
class ReviewServiceCreateTest {

    @Autowired
    private ReviewService reviewService;

    @Autowired
    private ReservationService reservationService;

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private SpaceDataAccess spaceDataAccess;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private MemberRepository memberRepository;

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

    // ===== 성공 =====

    @Test
    @DisplayName("확정 + 이용 끝난 예약 -> 리뷰 저장, 지점 번호는 공간의 지점")
    void createOnEndedConfirmed() {
        Long id = saveConfirmed(daysAgo(1));

        Review review = reviewService.create(memberId, id, 5, "  깨끗하고 좋았어요  ");

        Long branchId = spaceDataAccess.findById(spaceId).orElseThrow().getBranch().getId();
        assertThat(review.getId()).isNotNull();
        assertThat(review.getReservationId()).isEqualTo(id);
        assertThat(review.getMemberId()).isEqualTo(memberId);
        assertThat(review.getBranchId()).isEqualTo(branchId);
        assertThat(review.getScore()).isEqualTo(5);
        assertThat(review.getComment()).isEqualTo("깨끗하고 좋았어요");   // 앞뒤 공백 제거
        assertThat(review.getDeletedAt()).isNull();
    }

    @Test
    @DisplayName("이용 완료(COMPLETED) 예약 -> 리뷰 저장")
    void createOnCompleted() {
        Long id = saveConfirmed(daysAgo(1));
        reservationService.completeFinishedReservations();

        Review review = reviewService.create(memberId, id, 4, "좋아요");

        assertThat(review.getId()).isNotNull();
    }

    @Test
    @DisplayName("내용이 비어 있으면 null로 저장 (별점만 남기기)")
    void createWithBlankComment() {
        Long id = saveConfirmed(daysAgo(1));

        Review review = reviewService.create(memberId, id, 3, "   ");

        assertThat(review.getComment()).isNull();
    }

    @Test
    @DisplayName("이용 종료 4일 뒤 -> 아직 작성 가능")
    void createWithinPeriod() {
        Long id = saveConfirmed(daysAgo(4));

        Review review = reviewService.create(memberId, id, 5, null);

        assertThat(review.getId()).isNotNull();
    }

    // ===== 실패: 예약 =====

    @Test
    @DisplayName("남의 예약 -> RESERVATION_NOT_FOUND")
    void createOnOthers() {
        Long id = saveConfirmed(daysAgo(1));

        assertError(() -> reviewService.create(otherMemberId, id, 5, "남의 예약"),
                ReviewErrorCode.RESERVATION_NOT_FOUND);
    }

    @Test
    @DisplayName("없는 예약 -> RESERVATION_NOT_FOUND")
    void createOnNotFound() {
        assertError(() -> reviewService.create(memberId, 999_999_999L, 5, "없는 예약"),
                ReviewErrorCode.RESERVATION_NOT_FOUND);
    }

    // ===== 실패: 이용이 안 끝남 =====

    @Test
    @DisplayName("아직 이용 전인 확정 예약 -> REVIEW_NOT_ALLOWED")
    void createOnFutureConfirmed() {
        Long id = saveConfirmed(daysAgo(-1));   // 내일

        assertError(() -> reviewService.create(memberId, id, 5, "아직 안 씀"),
                ReviewErrorCode.REVIEW_NOT_ALLOWED);
    }

    @Test
    @DisplayName("결제 대기 예약 -> REVIEW_NOT_ALLOWED")
    void createOnPending() {
        Long id = savePending(daysAgo(1));

        assertError(() -> reviewService.create(memberId, id, 5, "결제 안 함"),
                ReviewErrorCode.REVIEW_NOT_ALLOWED);
    }

    @Test
    @DisplayName("취소된 예약 -> REVIEW_NOT_ALLOWED")
    void createOnCanceled() {
        Long id = saveConfirmed(daysAgo(1));
        reservationService.cancel(id);   // 결제 쪽 취소로 CANCELED
        entityManager.clear();           // cancel도 JPA 기억을 안 비우므로 다시 읽게 비움

        assertError(() -> reviewService.create(memberId, id, 5, "취소함"),
                ReviewErrorCode.REVIEW_NOT_ALLOWED);
    }

    // ===== 실패: 기간, 중복 =====

    @Test
    @DisplayName("이용 종료 5일이 지남 -> REVIEW_PERIOD_PASSED")
    void createAfterPeriod() {
        Long id = saveConfirmed(daysAgo(6));

        assertError(() -> reviewService.create(memberId, id, 5, "너무 늦음"),
                ReviewErrorCode.REVIEW_PERIOD_PASSED);
    }

    @Test
    @DisplayName("같은 예약에 두 번 작성 -> REVIEW_ALREADY_EXISTS")
    void createTwice() {
        Long id = saveConfirmed(daysAgo(1));
        reviewService.create(memberId, id, 5, "첫 리뷰");

        assertError(() -> reviewService.create(memberId, id, 1, "두 번째"),
                ReviewErrorCode.REVIEW_ALREADY_EXISTS);
    }

    // ===== 도우미 =====

    // n일 전 정각 시작 (음수면 n일 뒤)
    private OffsetDateTime daysAgo(int days) {
        return OffsetDateTime.now(ZoneId.of("Asia/Seoul"))
                .minusDays(days).truncatedTo(ChronoUnit.HOURS);
    }

    // 결제 대기 예약 저장 (1시간짜리)
    private Long savePending(OffsetDateTime startAt) {
        Reservation saved = reservationRepository.save(Reservation.createPending(
                memberId, spaceId, startAt, startAt.plusHours(1), 2, "review 테스트", 10000L, 10000L));
        return saved.getId();
    }

    // 확정 예약 저장 (결제 대기로 만든 뒤 confirm)
    private Long saveConfirmed(OffsetDateTime startAt) {
        Long id = savePending(startAt);
        reservationService.confirm(id);
        // confirm은 JPA가 기억하는 값을 안 비우므로(결제 쪽 때문),
        // 실제처럼 DB에서 다시 읽도록 비워 줌
        entityManager.clear();
        return id;
    }

    // 지정한 에러코드의 BusinessException이 나는지 확인
    private void assertError(ThrowingCallable call, ReviewErrorCode errorCode) {
        assertThatThrownBy(call)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(errorCode);
    }
}