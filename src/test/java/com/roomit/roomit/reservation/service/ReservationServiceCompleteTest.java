package com.roomit.roomit.reservation.service;

import com.roomit.roomit.branch.repository.BranchDataAccess;
import com.roomit.roomit.member.repository.MemberRepository;
import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.domain.ReservationStatus;
import com.roomit.roomit.reservation.repository.ReservationRepository;
import com.roomit.roomit.space.repository.SpaceDataAccess;
import com.roomit.roomit.support.TestData;
import jakarta.persistence.EntityManager;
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

@SpringBootTest
@Transactional   // 테스트가 끝나면 DB 변경을 전부 되돌림
class ReservationServiceCompleteTest {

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
    private Long spaceId;

    @BeforeEach
    void setUp() {
        memberId = TestData.saveMember(memberRepository);
        spaceId = TestData.saveSpace(branchDataAccess, spaceDataAccess).getId();
    }

    @Test
    @DisplayName("이용 시간이 끝난 확정 예약 -> COMPLETED")
    void completeFinishedConfirmed() {
        Long id = saveConfirmed(yesterday());

        int count = reservationService.completeFinishedReservations();

        assertThat(count).isGreaterThanOrEqualTo(1);   // DB에 원래 있던 예약도 같이 바뀔 수 있어서 1개 이상
        assertThat(statusOf(id)).isEqualTo(ReservationStatus.COMPLETED);
    }

    @Test
    @DisplayName("아직 이용 전인 확정 예약 -> 그대로 CONFIRMED")
    void keepFutureConfirmed() {
        Long id = saveConfirmed(tomorrow());

        reservationService.completeFinishedReservations();

        assertThat(statusOf(id)).isEqualTo(ReservationStatus.CONFIRMED);
    }

    @Test
    @DisplayName("끝난 시간이 지나도 결제 대기 예약은 안 바뀜")
    void keepPending() {
        Long id = savePending(yesterday());

        reservationService.completeFinishedReservations();

        assertThat(statusOf(id)).isEqualTo(ReservationStatus.PENDING_PAYMENT);
    }

    @Test
    @DisplayName("끝난 시간이 지나도 취소된 예약은 안 바뀜")
    void keepCanceled() {
        Long id = saveConfirmed(yesterday());
        reservationService.cancel(id);   // 결제 쪽 취소로 CANCELED

        reservationService.completeFinishedReservations();

        assertThat(statusOf(id)).isEqualTo(ReservationStatus.CANCELED);
    }

    @Test
    @DisplayName("이용 완료된 예약은 결제 쪽에서 취소 불가 (INVALID_STATUS)")
    void cannotCancelCompleted() {
        Long id = saveConfirmed(yesterday());
        reservationService.completeFinishedReservations();

        ReservationCancelResult result = reservationService.cancel(id);

        assertThat(result).isEqualTo(ReservationCancelResult.INVALID_STATUS);
        assertThat(statusOf(id)).isEqualTo(ReservationStatus.COMPLETED);
    }

    // ===== 도우미 =====

    // 어제 정각 시작 (이미 끝난 예약)
    private OffsetDateTime yesterday() {
        return OffsetDateTime.now(ZoneId.of("Asia/Seoul")).minusDays(1).truncatedTo(ChronoUnit.HOURS);
    }

    // 내일 정각 시작 (아직 안 끝난 예약)
    private OffsetDateTime tomorrow() {
        return OffsetDateTime.now(ZoneId.of("Asia/Seoul")).plusDays(1).truncatedTo(ChronoUnit.HOURS);
    }

    // 결제 대기 예약 저장 (1시간짜리)
    private Long savePending(OffsetDateTime startAt) {
        Reservation saved = reservationRepository.save(Reservation.createPending(
                memberId, spaceId, startAt, startAt.plusHours(1), 2, "complete 테스트", 10000L, 10000L));
        return saved.getId();
    }

    // 확정 예약 저장 (결제 대기로 만든 뒤 confirm)
    private Long saveConfirmed(OffsetDateTime startAt) {
        Long id = savePending(startAt);
        reservationService.confirm(id);   // 결제 만료(10분)는 저장 시점 기준이라 지난 시간 예약도 확정 가능
        return id;
    }

    // DB에서 현재 상태 다시 읽기
    private ReservationStatus statusOf(Long id) {
        entityManager.clear();
        return reservationRepository.findById(id).orElseThrow().getStatus();
    }
}