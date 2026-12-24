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
class ReservationServiceUpdatedAtTest {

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
    @DisplayName("예약을 만들면 updatedAt이 채워짐 (@UpdateTimestamp)")
    void filledOnCreate() {
        Long id = savePending(tomorrow());

        assertThat(reload(id).getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("확정하면 updatedAt이 확정 시각으로 바뀜")
    void updatedOnConfirm() {
        Long id = savePending(tomorrow());
        OffsetDateTime before = OffsetDateTime.now().minusSeconds(1);

        reservationService.confirm(id);

        Reservation reservation = reload(id);
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.CONFIRMED);
        assertThat(reservation.getUpdatedAt()).isAfter(before);
    }

    @Test
    @DisplayName("취소하면 updatedAt이 취소 시각(canceledAt)과 같음")
    void updatedOnCancel() {
        Long id = savePending(tomorrow());

        reservationService.cancelMyReservation(id, memberId);

        Reservation reservation = reload(id);
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.CANCELED);
        assertThat(reservation.getUpdatedAt()).isEqualTo(reservation.getCanceledAt());
    }

    @Test
    @DisplayName("만료되면 updatedAt이 바뀜")
    void updatedOnExpire() {
        Long id = savePending(tomorrow());
        OffsetDateTime before = OffsetDateTime.now().minusSeconds(1);

        // 11분 뒤라고 치고 만료 처리 (스케줄러가 돈 것처럼)
        reservationRepository.expireOverdue(ReservationStatus.PENDING_PAYMENT,
                ReservationStatus.EXPIRED, OffsetDateTime.now().plusMinutes(11));

        Reservation reservation = reload(id);
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.EXPIRED);
        assertThat(reservation.getUpdatedAt()).isAfter(before);
    }

    @Test
    @DisplayName("이용 완료되면 updatedAt이 바뀜")
    void updatedOnComplete() {
        Long id = savePending(yesterday());
        reservationService.confirm(id);
        OffsetDateTime before = OffsetDateTime.now().minusSeconds(1);

        reservationService.completeFinishedReservations();

        Reservation reservation = reload(id);
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.COMPLETED);
        assertThat(reservation.getUpdatedAt()).isAfter(before);
    }

    // ===== 도우미 =====

    private OffsetDateTime tomorrow() {
        return OffsetDateTime.now(ZoneId.of("Asia/Seoul")).plusDays(1).truncatedTo(ChronoUnit.HOURS);
    }

    private OffsetDateTime yesterday() {
        return OffsetDateTime.now(ZoneId.of("Asia/Seoul")).minusDays(1).truncatedTo(ChronoUnit.HOURS);
    }

    // 결제 대기 예약 저장 (1시간짜리)
    private Long savePending(OffsetDateTime startAt) {
        Reservation saved = reservationRepository.saveAndFlush(Reservation.createPending(
                memberId, spaceId, startAt, startAt.plusHours(1), 2, "updatedAt 테스트", 10000L, 10000L));
        return saved.getId();
    }

    // DB에서 다시 읽기 (JPA에 남아 있는 예전 값을 비우고 읽음)
    private Reservation reload(Long id) {
        entityManager.clear();
        return reservationRepository.findById(id).orElseThrow();
    }
}