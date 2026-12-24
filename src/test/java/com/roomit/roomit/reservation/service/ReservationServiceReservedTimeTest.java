package com.roomit.roomit.reservation.service;

import com.roomit.roomit.branch.domain.Branch;
import com.roomit.roomit.branch.repository.BranchDataAccess;
import com.roomit.roomit.member.repository.MemberRepository;
import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.domain.ReservationStatus;
import com.roomit.roomit.reservation.repository.ReservationRepository;
import com.roomit.roomit.reservation.service.dto.ReservedTimeSlot;
import com.roomit.roomit.space.domain.Space;
import com.roomit.roomit.space.repository.SpaceDataAccess;
import com.roomit.roomit.support.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional   // 테스트가 끝나면 DB 변경을 전부 되돌림
class ReservationServiceReservedTimeTest {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    @Autowired
    private ReservationService reservationService;

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private BranchDataAccess branchDataAccess;

    @Autowired
    private SpaceDataAccess spaceDataAccess;

    private Space space;
    private Space otherSpace;

    @Autowired
    private MemberRepository memberRepository;

    private Long memberId;

    @BeforeEach
    void setUp() {
        memberId = TestData.saveMember(memberRepository);
        // 테스트용 지점과 방 (DB에 원래 있던 예약과 섞이지 않게)
        Branch branch = branchDataAccess.save(Branch.create("예약시간 테스트 지점", "서울시 테스트구",
                null, new BigDecimal("37.5000000"), new BigDecimal("127.0000000")));
        space = spaceDataAccess.saveAndFlush(Space.create(branch, "방A", 4, 10000L));
        otherSpace = spaceDataAccess.saveAndFlush(Space.create(branch, "방B", 4, 10000L));
    }

    @Test
    @DisplayName("4주 안의 결제 대기·확정 예약이 시작 시간 순으로 나옴")
    void includesPendingAndConfirmedInOrder() {
        Long later = savePending(space, daysLater(3, 14));     // 3일 뒤 14시
        Long earlier = saveConfirmed(space, daysLater(1, 10)); // 1일 뒤 10시 (확정)

        List<ReservedTimeSlot> slots = reservationService.findReservedTimeSlots(space.getId());

        assertThat(slots).hasSize(2);
        assertThat(slots.get(0).startAt()).isEqualTo(startOf(earlier));   // 빠른 것부터
        assertThat(slots.get(1).startAt()).isEqualTo(startOf(later));
    }

    @Test
    @DisplayName("4주를 넘는 예약은 나오지 않음")
    void excludesAfterFourWeeks() {
        savePending(space, daysLater(2, 10));    // 포함
        savePending(space, daysLater(35, 10));   // 5주 뒤 -> 제외

        List<ReservedTimeSlot> slots = reservationService.findReservedTimeSlots(space.getId());

        assertThat(slots).hasSize(1);
    }

    @Test
    @DisplayName("취소·만료된 예약은 시간을 막지 않아서 나오지 않음")
    void excludesCanceledAndExpired() {
        savePending(space, daysLater(1, 10));
        Long canceled = savePending(space, daysLater(1, 12));
        reservationService.cancelMyReservation(canceled, memberId);         // 취소 -> 제외
        savePending(space, daysLater(1, 14));
        reservationRepository.expireOverdue(ReservationStatus.PENDING_PAYMENT,
                ReservationStatus.EXPIRED, OffsetDateTime.now().plusMinutes(11));  // 남은 결제 대기 전부 만료 -> 제외
        saveConfirmed(space, daysLater(2, 10));                               // 확정 -> 포함

        List<ReservedTimeSlot> slots = reservationService.findReservedTimeSlots(space.getId());

        assertThat(slots).hasSize(1);
        assertThat(slots.get(0).startAt())
                .isEqualTo(daysLater(2, 10).withOffsetSameInstant(ZoneOffset.ofHours(9)));
    }

    @Test
    @DisplayName("다른 방의 예약은 나오지 않음")
    void excludesOtherSpace() {
        savePending(space, daysLater(1, 10));
        savePending(otherSpace, daysLater(1, 12));

        List<ReservedTimeSlot> slots = reservationService.findReservedTimeSlots(space.getId());

        assertThat(slots).hasSize(1);
    }

    @Test
    @DisplayName("시간이 한국 시간(+09:00)으로 나옴")
    void returnsKoreanOffset() {
        savePending(space, daysLater(1, 10));

        List<ReservedTimeSlot> slots = reservationService.findReservedTimeSlots(space.getId());

        assertThat(slots.get(0).startAt().getOffset()).isEqualTo(ZoneOffset.ofHours(9));
        assertThat(slots.get(0).endAt().getOffset()).isEqualTo(ZoneOffset.ofHours(9));
    }

    // ===== 도우미 =====

    // 오늘(한국 시간)부터 days일 뒤 hour시 정각
    private OffsetDateTime daysLater(int days, int hour) {
        return LocalDate.now(KST).plusDays(days).atTime(hour, 0).atZone(KST).toOffsetDateTime();
    }

    // 결제 대기 예약 저장 (1시간짜리)
    private Long savePending(Space target, OffsetDateTime startAt) {
        Reservation saved = reservationRepository.save(Reservation.createPending(
                memberId, target.getId(), startAt, startAt.plusHours(1), 2, "예약시간 테스트", 10000L, 10000L));
        return saved.getId();
    }

    // 확정 예약 저장 (결제 대기로 만든 뒤 confirm)
    private Long saveConfirmed(Space target, OffsetDateTime startAt) {
        Long id = savePending(target, startAt);
        reservationService.confirm(id);
        return id;
    }

    // 저장한 예약의 시작 시간 (+09:00으로 맞춰서 비교)
    private OffsetDateTime startOf(Long id) {
        return reservationRepository.findById(id).orElseThrow()
                .getStartAt().withOffsetSameInstant(ZoneOffset.ofHours(9));
    }
}