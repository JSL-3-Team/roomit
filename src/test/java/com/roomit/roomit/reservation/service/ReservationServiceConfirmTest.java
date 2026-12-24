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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional   // 테스트가 끝나면 DB 변경을 전부 되돌림
class ReservationServiceConfirmTest {

    @Autowired
    private ReservationService reservationService;

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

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
    @DisplayName("결제 대기 예약을 확정하면 CONFIRMED")
    void confirmPending() {
        Long id = savePending();

        ReservationConfirmResult result = reservationService.confirm(id);

        assertThat(result).isEqualTo(ReservationConfirmResult.CONFIRMED);
        assertThat(result.isSuccess()).isTrue();
        assertThat(statusOf(id)).isEqualTo(ReservationStatus.CONFIRMED);
    }

    @Test
    @DisplayName("같은 예약을 두 번 확정하면 두 번째는 ALREADY_CONFIRMED (성공)")
    void confirmTwice() {
        Long id = savePending();
        reservationService.confirm(id);

        ReservationConfirmResult result = reservationService.confirm(id);

        assertThat(result).isEqualTo(ReservationConfirmResult.ALREADY_CONFIRMED);
        assertThat(result.isSuccess()).isTrue();
    }

    @Test
    @DisplayName("만료된 예약을 확정하면 EXPIRED (실패), 상태는 그대로")
    void confirmExpired() {
        Long id = savePending();
        // 11분 뒤라고 치고 만료 처리 (스케줄러가 돈 것처럼)
        reservationRepository.expireOverdue(ReservationStatus.PENDING_PAYMENT,
                ReservationStatus.EXPIRED, OffsetDateTime.now().plusMinutes(11));

        ReservationConfirmResult result = reservationService.confirm(id);

        assertThat(result).isEqualTo(ReservationConfirmResult.EXPIRED);
        assertThat(result.isSuccess()).isFalse();
        assertThat(statusOf(id)).isEqualTo(ReservationStatus.EXPIRED);
    }

    @Test
    @DisplayName("취소된 예약을 확정하면 INVALID_STATUS (실패)")
    void confirmCanceled() {
        Long id = savePending();
        // DB 값을 직접 바꿈
        jdbcTemplate.update("update reservation set status = 'CANCELED' where reservation_id = ?", id);

        ReservationConfirmResult result = reservationService.confirm(id);

        assertThat(result).isEqualTo(ReservationConfirmResult.INVALID_STATUS);
        assertThat(result.isSuccess()).isFalse();
    }

    @Test
    @DisplayName("없는 예약을 확정하면 NOT_FOUND (실패)")
    void confirmNotFound() {
        ReservationConfirmResult result = reservationService.confirm(999_999_999L);

        assertThat(result).isEqualTo(ReservationConfirmResult.NOT_FOUND);
        assertThat(result.isSuccess()).isFalse();
    }

    @Test
    @DisplayName("confirm을 불러도 같은 트랜잭션의 다른 엔티티는 계속 관리됨 (결제 쪽 변경이 저장되는지)")
    void confirmKeepsOtherEntitiesManaged() {
        Long id = savePending();
        // 결제 쪽이 들고 있는 엔티티 역할 (같은 트랜잭션에서 불러 둔 다른 엔티티)
        Reservation other = reservationRepository.findById(savePending()).orElseThrow();

        reservationService.confirm(id);

        // 비워졌다면 false -> 이후 변경이 저장되지 않음
        assertThat(entityManager.contains(other)).isTrue();
    }

    // 결제 대기 예약 하나 저장 (내일, 정각, 1시간)
    private Long savePending() {
        OffsetDateTime startAt = OffsetDateTime.now(ZoneId.of("Asia/Seoul"))
                .plusDays(1).truncatedTo(ChronoUnit.HOURS);
        Reservation saved = reservationRepository.save(Reservation.createPending(
                memberId, spaceId, startAt, startAt.plusHours(1), 2, "confirm 테스트", 10000L, 10000L));
        return saved.getId();
    }

    // DB에서 현재 상태 다시 읽기 (JPA에 남아 있는 예전 값을 비우고 읽음)
    private ReservationStatus statusOf(Long id) {
        entityManager.clear();
        return reservationRepository.findById(id).orElseThrow().getStatus();
    }
}