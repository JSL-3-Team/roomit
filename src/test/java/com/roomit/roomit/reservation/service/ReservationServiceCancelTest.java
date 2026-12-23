package com.roomit.roomit.reservation.service;

import com.roomit.roomit.branch.repository.BranchDataAccess;
import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.member.repository.MemberRepository;
import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.domain.ReservationStatus;
import com.roomit.roomit.reservation.exception.ReservationErrorCode;
import com.roomit.roomit.reservation.repository.ReservationRepository;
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
class ReservationServiceCancelTest {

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

    // ===== 사용자 취소 =====

    @Test
    @DisplayName("사용자: 본인 결제 대기 예약 취소 -> CANCELED, 취소 시각 기록")
    void cancelMyPending() {
        Long id = saveTomorrow();

        reservationService.cancelMyReservation(id, memberId);

        Reservation reservation = reload(id);
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.CANCELED);
        assertThat(reservation.getCanceledAt()).isNotNull();
    }

    @Test
    @DisplayName("사용자: 남의 예약 취소 -> 404, 상태 그대로")
    void cancelOthers() {
        Long id = saveTomorrow();

        assertError(() -> reservationService.cancelMyReservation(id, otherMemberId),
                ReservationErrorCode.RESERVATION_NOT_FOUND);
        assertThat(reload(id).getStatus()).isEqualTo(ReservationStatus.PENDING_PAYMENT);
    }

    @Test
    @DisplayName("사용자: 이미 취소된 예약 -> RESERVATION_ALREADY_CANCELED")
    void cancelTwice() {
        Long id = saveTomorrow();
        reservationService.cancelMyReservation(id, memberId);

        assertError(() -> reservationService.cancelMyReservation(id, memberId),
                ReservationErrorCode.RESERVATION_ALREADY_CANCELED);
    }

    @Test
    @DisplayName("사용자: 확정 예약 -> RESERVATION_REFUND_REQUIRED, 상태 그대로")
    void cancelConfirmedByUser() {
        Long id = saveTomorrow();
        reservationService.confirm(id);

        assertError(() -> reservationService.cancelMyReservation(id, memberId),
                ReservationErrorCode.RESERVATION_REFUND_REQUIRED);
        assertThat(reload(id).getStatus()).isEqualTo(ReservationStatus.CONFIRMED);
    }

    @Test
    @DisplayName("사용자: 만료된 예약 -> RESERVATION_EXPIRED")
    void cancelExpired() {
        Long id = saveTomorrow();
        // 11분 뒤라고 치고 만료 처리 (스케줄러가 돈 것처럼)
        reservationRepository.expireOverdue(ReservationStatus.PENDING_PAYMENT,
                ReservationStatus.EXPIRED, OffsetDateTime.now().plusMinutes(11));

        assertError(() -> reservationService.cancelMyReservation(id, memberId),
                ReservationErrorCode.RESERVATION_EXPIRED);
    }

    @Test
    @DisplayName("사용자: 이용 시작 시간이 지난 결제 대기 예약 -> CANCEL_PERIOD_PASSED")
    void cancelAfterStart() {
        // 시작이 1시간 전인 결제 대기 예약 (결제 만료는 아직 안 됨)
        OffsetDateTime startAt = OffsetDateTime.now(ZoneId.of("Asia/Seoul"))
                .minusHours(1).truncatedTo(ChronoUnit.HOURS);
        Long id = save(startAt);

        assertError(() -> reservationService.cancelMyReservation(id, memberId),
                ReservationErrorCode.CANCEL_PERIOD_PASSED);
    }

    // ===== 관리자 취소 =====

    @Test
    @DisplayName("관리자: 회원 상관없이 결제 대기 예약 취소 -> CANCELED")
    void cancelByAdmin() {
        Long id = saveTomorrow();

        reservationService.cancelByAdmin(id);

        assertThat(reload(id).getStatus()).isEqualTo(ReservationStatus.CANCELED);
    }

    @Test
    @DisplayName("관리자: 없는 예약 -> RESERVATION_NOT_FOUND")
    void cancelByAdminNotFound() {
        assertError(() -> reservationService.cancelByAdmin(999_999_999L),
                ReservationErrorCode.RESERVATION_NOT_FOUND);
    }

    // ===== 결제 쪽 취소 (확정 예약) =====

    @Test
    @DisplayName("결제: 확정 예약 취소 -> CANCELED (성공), 취소 시각 기록")
    void cancelConfirmed() {
        Long id = saveTomorrow();
        reservationService.confirm(id);

        ReservationCancelResult result = reservationService.cancel(id);

        assertThat(result).isEqualTo(ReservationCancelResult.CANCELED);
        assertThat(result.isSuccess()).isTrue();
        Reservation reservation = reload(id);
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.CANCELED);
        assertThat(reservation.getCanceledAt()).isNotNull();
    }

    @Test
    @DisplayName("결제: 두 번 취소 -> 두 번째는 ALREADY_CANCELED (성공)")
    void cancelConfirmedTwice() {
        Long id = saveTomorrow();
        reservationService.confirm(id);
        reservationService.cancel(id);

        ReservationCancelResult result = reservationService.cancel(id);

        assertThat(result).isEqualTo(ReservationCancelResult.ALREADY_CANCELED);
        assertThat(result.isSuccess()).isTrue();
    }

    @Test
    @DisplayName("결제: 결제 대기 예약 -> INVALID_STATUS (실패)")
    void cancelPendingByPayment() {
        Long id = saveTomorrow();

        ReservationCancelResult result = reservationService.cancel(id);

        assertThat(result).isEqualTo(ReservationCancelResult.INVALID_STATUS);
        assertThat(result.isSuccess()).isFalse();
    }

    @Test
    @DisplayName("결제: 없는 예약 -> NOT_FOUND (실패)")
    void cancelNotFoundByPayment() {
        ReservationCancelResult result = reservationService.cancel(999_999_999L);

        assertThat(result).isEqualTo(ReservationCancelResult.NOT_FOUND);
        assertThat(result.isSuccess()).isFalse();
    }

    @Test
    @DisplayName("결제: cancel을 불러도 같은 트랜잭션의 다른 엔티티는 계속 관리됨")
    void cancelKeepsOtherEntitiesManaged() {
        Long id = saveTomorrow();
        reservationService.confirm(id);
        // 결제 쪽이 들고 있는 엔티티 역할
        Reservation other = reservationRepository.findById(saveTomorrow()).orElseThrow();

        reservationService.cancel(id);

        assertThat(entityManager.contains(other)).isTrue();
    }

    // ===== 도우미 =====

    // 내일 정각, 1시간짜리 결제 대기 예약
    private Long saveTomorrow() {
        return save(OffsetDateTime.now(ZoneId.of("Asia/Seoul"))
                .plusDays(1).truncatedTo(ChronoUnit.HOURS));
    }

    private Long save(OffsetDateTime startAt) {
        Reservation saved = reservationRepository.save(Reservation.createPending(
                memberId, spaceId, startAt, startAt.plusHours(1), 2, "cancel 테스트", 10000L, 10000L));
        return saved.getId();
    }

    // DB에서 다시 읽기 (JPA에 남아 있는 예전 값을 비우고 읽음)
    private Reservation reload(Long id) {
        entityManager.clear();
        return reservationRepository.findById(id).orElseThrow();
    }

    // 지정한 에러코드의 BusinessException이 나는지 확인
    private void assertError(ThrowingCallable call, ReservationErrorCode errorCode) {
        assertThatThrownBy(call)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(errorCode);
    }
}