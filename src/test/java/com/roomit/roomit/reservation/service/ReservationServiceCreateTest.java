package com.roomit.roomit.reservation.service;

import com.roomit.roomit.branch.domain.Branch;
import com.roomit.roomit.branch.repository.BranchDataAccess;
import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.domain.ReservationStatus;
import com.roomit.roomit.reservation.exception.ReservationErrorCode;
import com.roomit.roomit.space.domain.Space;
import com.roomit.roomit.space.domain.SpaceStatus;
import com.roomit.roomit.space.repository.SpaceDataAccess;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional   // 테스트가 끝나면 DB 변경을 전부 되돌림
class ReservationServiceCreateTest {

    private static final Long MEMBER_ID = 1L;
    private static final int CAPACITY = 4;
    private static final long PRICE_HOUR = 15000L;

    @Autowired
    private ReservationService reservationService;

    @Autowired
    private BranchDataAccess branchDataAccess;

    @Autowired
    private SpaceDataAccess spaceDataAccess;

    private Branch branch;
    private OffsetDateTime startAt;

    @BeforeEach
    void setUp() {
        // 테스트용 지점 (테스트 끝나면 되돌려짐)
        branch = branchDataAccess.save(Branch.create("테스트 지점", "서울시 테스트구",
                null, new BigDecimal("37.5000000"), new BigDecimal("127.0000000")));
        // 내일 정각
        startAt = OffsetDateTime.now(ZoneId.of("Asia/Seoul"))
                .plusDays(1).truncatedTo(ChronoUnit.HOURS);
    }

    @Test
    @DisplayName("정상 예약: 공간 가격으로 금액 계산, 결제 대기로 생성")
    void createWithSpacePrice() {
        Space space = saveSpace("방A");

        Reservation reservation = reservationService.create(MEMBER_ID, space.getId(),
                startAt, startAt.plusHours(2), 2, null);

        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.PENDING_PAYMENT);
        assertThat(reservation.getPricePerHour()).isEqualTo(PRICE_HOUR);
        assertThat(reservation.getTotalPrice()).isEqualTo(PRICE_HOUR * 2);   // 2시간
    }

    @Test
    @DisplayName("정원과 같은 인원은 예약 가능")
    void createWithFullCapacity() {
        Space space = saveSpace("방B");

        Reservation reservation = reservationService.create(MEMBER_ID, space.getId(),
                startAt, startAt.plusHours(1), CAPACITY, null);

        assertThat(reservation.getHeadcount()).isEqualTo(CAPACITY);
    }

    @Test
    @DisplayName("정원 초과 -> HEADCOUNT_EXCEEDED")
    void createOverCapacity() {
        Space space = saveSpace("방C");

        assertError(() -> reservationService.create(MEMBER_ID, space.getId(),
                        startAt, startAt.plusHours(1), CAPACITY + 1, null),
                ReservationErrorCode.HEADCOUNT_EXCEEDED);
    }

    @Test
    @DisplayName("예약 불가 상태의 방 -> SPACE_NOT_AVAILABLE")
    void createUnavailableSpace() {
        Space space = saveSpace("방D");
        space.update(space.getName(), CAPACITY, PRICE_HOUR, SpaceStatus.UNAVAILABLE);
        spaceDataAccess.saveAndFlush(space);

        assertError(() -> reservationService.create(MEMBER_ID, space.getId(),
                        startAt, startAt.plusHours(1), 2, null),
                ReservationErrorCode.SPACE_NOT_AVAILABLE);
    }

    @Test
    @DisplayName("삭제된 방 -> SPACE_NOT_FOUND")
    void createDeletedSpace() {
        Space space = saveSpace("방E");
        space.delete();
        spaceDataAccess.saveAndFlush(space);

        assertError(() -> reservationService.create(MEMBER_ID, space.getId(),
                        startAt, startAt.plusHours(1), 2, null),
                ReservationErrorCode.SPACE_NOT_FOUND);
    }

    @Test
    @DisplayName("없는 방 -> SPACE_NOT_FOUND")
    void createNotFoundSpace() {
        assertError(() -> reservationService.create(MEMBER_ID, 999_999_999L,
                        startAt, startAt.plusHours(1), 2, null),
                ReservationErrorCode.SPACE_NOT_FOUND);
    }

    // ===== 도우미 =====

    private Space saveSpace(String name) {
        return spaceDataAccess.saveAndFlush(Space.create(branch, name, CAPACITY, PRICE_HOUR));
    }

    private void assertError(ThrowingCallable call, ReservationErrorCode errorCode) {
        assertThatThrownBy(call)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(errorCode);
    }
}