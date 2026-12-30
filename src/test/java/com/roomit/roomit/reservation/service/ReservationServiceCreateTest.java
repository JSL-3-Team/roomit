package com.roomit.roomit.reservation.service;

import com.roomit.roomit.branch.domain.Branch;
import com.roomit.roomit.branch.domain.BranchOperatingHour;
import com.roomit.roomit.branch.domain.StoreStatus;
import com.roomit.roomit.branch.repository.BranchDataAccess;
import com.roomit.roomit.branch.repository.BranchOperatingHourDataAccess;
import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.member.repository.MemberRepository;
import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.domain.ReservationStatus;
import com.roomit.roomit.reservation.exception.ReservationErrorCode;
import com.roomit.roomit.space.domain.Space;
import com.roomit.roomit.space.domain.SpaceStatus;
import com.roomit.roomit.space.repository.SpaceDataAccess;
import com.roomit.roomit.support.TestData;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional   // 테스트가 끝나면 DB 변경을 전부 되돌림
class ReservationServiceCreateTest {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final int CAPACITY = 4;
    private static final long PRICE_HOUR = 15000L;
    private static final LocalTime OPEN = LocalTime.of(9, 0);
    private static final LocalTime CLOSE = LocalTime.of(22, 0);

    @Autowired
    private ReservationService reservationService;

    @Autowired
    private BranchDataAccess branchDataAccess;

    @Autowired
    private BranchOperatingHourDataAccess branchOperatingHourDataAccess;

    @Autowired
    private SpaceDataAccess spaceDataAccess;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Branch branch;
    private LocalDate tomorrow;

    @Autowired
    private MemberRepository memberRepository;

    private Long memberId;

    @BeforeEach
    void setUp() {
        memberId = TestData.saveMember(memberRepository);
        // 테스트용 지점 + 월~일 09:00~22:00 영업시간 (테스트 끝나면 되돌려짐)
        branch = saveBranch("테스트 지점");
        for (short day = 1; day <= 7; day++) {
            branchOperatingHourDataAccess.save(BranchOperatingHour.create(branch, day, OPEN, CLOSE, false));
        }
        tomorrow = LocalDate.now(KST).plusDays(1);
    }

    // ===== 공간 연결 =====

    @Test
    @DisplayName("정상 예약: 공간 가격으로 금액 계산, 결제 대기로 생성")
    void createWithSpacePrice() {
        Space space = saveSpace(branch, "방A");

        Reservation reservation = reservationService.create(memberId, space.getId(),
                at(14), at(16), 2, null);

        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.PENDING_PAYMENT);
        assertThat(reservation.getPricePerHour()).isEqualTo(PRICE_HOUR);
        assertThat(reservation.getTotalPrice()).isEqualTo(PRICE_HOUR * 2);   // 2시간
    }

    @Test
    @DisplayName("정원과 같은 인원은 예약 가능")
    void createWithFullCapacity() {
        Space space = saveSpace(branch, "방B");

        Reservation reservation = reservationService.create(memberId, space.getId(),
                at(14), at(15), CAPACITY, null);

        assertThat(reservation.getHeadcount()).isEqualTo(CAPACITY);
    }

    @Test
    @DisplayName("정원 초과 -> HEADCOUNT_EXCEEDED")
    void createOverCapacity() {
        Space space = saveSpace(branch, "방C");

        assertError(() -> reservationService.create(memberId, space.getId(),
                        at(14), at(15), CAPACITY + 1, null),
                ReservationErrorCode.HEADCOUNT_EXCEEDED);
    }

    @Test
    @DisplayName("예약 불가 상태의 방 -> SPACE_NOT_AVAILABLE")
    void createUnavailableSpace() {
        Space space = saveSpace(branch, "방D");
        space.update(space.getName(), CAPACITY, PRICE_HOUR, SpaceStatus.UNAVAILABLE);
        spaceDataAccess.saveAndFlush(space);

        assertError(() -> reservationService.create(memberId, space.getId(),
                        at(14), at(15), 2, null),
                ReservationErrorCode.SPACE_NOT_AVAILABLE);
    }

    @Test
    @DisplayName("삭제된 방 -> SPACE_NOT_FOUND")
    void createDeletedSpace() {
        Space space = saveSpace(branch, "방E");
        space.delete();
        spaceDataAccess.saveAndFlush(space);

        assertError(() -> reservationService.create(memberId, space.getId(),
                        at(14), at(15), 2, null),
                ReservationErrorCode.SPACE_NOT_FOUND);
    }

    @Test
    @DisplayName("없는 방 -> SPACE_NOT_FOUND")
    void createNotFoundSpace() {
        assertError(() -> reservationService.create(memberId, 999_999_999L,
                        at(14), at(15), 2, null),
                ReservationErrorCode.SPACE_NOT_FOUND);
    }

    // ===== 영업시간 =====

    @Test
    @DisplayName("닫는 시각에 딱 끝나는 예약은 가능 (21:00~22:00)")
    void endsExactlyAtClose() {
        Space space = saveSpace(branch, "방F");

        Reservation reservation = reservationService.create(memberId, space.getId(),
                at(21), at(22), 2, null);

        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.PENDING_PAYMENT);
    }

    @Test
    @DisplayName("여는 시간 전에 시작 -> OUTSIDE_OPERATING_HOURS (08:00~10:00)")
    void startsBeforeOpen() {
        Space space = saveSpace(branch, "방G");

        assertError(() -> reservationService.create(memberId, space.getId(),
                        at(8), at(10), 2, null),
                ReservationErrorCode.OUTSIDE_OPERATING_HOURS);
    }

    @Test
    @DisplayName("닫는 시간 뒤에 끝남 -> OUTSIDE_OPERATING_HOURS (21:00~23:00)")
    void endsAfterClose() {
        Space space = saveSpace(branch, "방H");

        assertError(() -> reservationService.create(memberId, space.getId(),
                        at(21), at(23), 2, null),
                ReservationErrorCode.OUTSIDE_OPERATING_HOURS);
    }

    @Test
    @DisplayName("휴무일 -> BRANCH_CLOSED_DAY")
    void closedDay() {
        Space space = saveSpace(branch, "방I");
        setHours(tomorrow, null, null, true);   // 내일 요일을 휴무로

        assertError(() -> reservationService.create(memberId, space.getId(),
                        at(14), at(15), 2, null),
                ReservationErrorCode.BRANCH_CLOSED_DAY);
    }

    @Test
    @DisplayName("임시/지정 휴무일 -> BRANCH_CLOSED_DAY (요일상 영업일이어도)")
    void branchHoliday() {
        Space space = saveSpace(branch, "방N");
        saveHoliday(tomorrow);

        assertError(() -> reservationService.create(memberId, space.getId(),
                        at(14), at(15), 2, null),
                ReservationErrorCode.BRANCH_CLOSED_DAY);
    }

    @Test
    @DisplayName("다른 날짜의 휴무일은 예약에 영향 없음")
    void holidayOnOtherDate() {
        Space space = saveSpace(branch, "방O");
        saveHoliday(tomorrow.plusDays(1));

        Reservation reservation = reservationService.create(memberId, space.getId(),
                at(14), at(15), 2, null);

        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.PENDING_PAYMENT);
    }

    @Test
    @DisplayName("영업시간이 등록 안 된 지점 -> BRANCH_CLOSED_DAY")
    void noOperatingHours() {
        Branch emptyBranch = saveBranch("영업시간 없는 지점");
        Space space = saveSpace(emptyBranch, "방J");

        assertError(() -> reservationService.create(memberId, space.getId(),
                        at(14), at(15), 2, null),
                ReservationErrorCode.BRANCH_CLOSED_DAY);
    }

    @Test
    @DisplayName("자정까지 영업(23:59:59)이면 23:00~24:00 예약 가능 (끝 = 다음 날 00:00)")
    void untilMidnight() {
        Space space = saveSpace(branch, "방K");
        setHours(tomorrow, OPEN, LocalTime.of(23, 59, 59), false);

        Reservation reservation = reservationService.create(memberId, space.getId(),
                at(23), midnight(), 2, null);

        assertThat(reservation.getTotalPrice()).isEqualTo(PRICE_HOUR);   // 정확히 1시간
    }

    @Test
    @DisplayName("22시에 닫는 날은 23:00~24:00 예약 불가")
    void midnightButClosesEarlier() {
        Space space = saveSpace(branch, "방L");

        assertError(() -> reservationService.create(memberId, space.getId(),
                        at(23), midnight(), 2, null),
                ReservationErrorCode.OUTSIDE_OPERATING_HOURS);
    }

    @Test
    @DisplayName("자정을 넘기는 예약은 불가 (23:00~다음 날 01:00)")
    void crossesMidnight() {
        Space space = saveSpace(branch, "방M");
        setHours(tomorrow, OPEN, LocalTime.of(23, 59, 59), false);

        assertError(() -> reservationService.create(memberId, space.getId(),
                        at(23), midnight().plusHours(1), 2, null),
                ReservationErrorCode.OUTSIDE_OPERATING_HOURS);
    }

    // ===== 지점 상태 =====

    @Test
    @DisplayName("영업 중단(CLOSED) 지점 -> BRANCH_NOT_AVAILABLE")
    void closedBranch() {
        Space space = saveSpace(branch, "방A");
        branch.changeStatus(StoreStatus.CLOSED);

        assertError(() -> reservationService.create(memberId, space.getId(),
                        at(10), at(11), 2, null),
                ReservationErrorCode.BRANCH_NOT_AVAILABLE);
    }

    @Test
    @DisplayName("폐점(TERMINATED) 지점 -> BRANCH_NOT_AVAILABLE")
    void terminatedBranch() {
        Space space = saveSpace(branch, "방A");
        branch.changeStatus(StoreStatus.TERMINATED);

        assertError(() -> reservationService.create(memberId, space.getId(),
                        at(10), at(11), 2, null),
                ReservationErrorCode.BRANCH_NOT_AVAILABLE);
    }

    @Test
    @DisplayName("삭제된 지점 -> BRANCH_NOT_AVAILABLE")
    void deletedBranch() {
        Space space = saveSpace(branch, "방A");
        branch.delete();

        assertError(() -> reservationService.create(memberId, space.getId(),
                        at(10), at(11), 2, null),
                ReservationErrorCode.BRANCH_NOT_AVAILABLE);
    }

    // ===== 4주 제한 =====

    @Test
    @DisplayName("27일 뒤(4주의 마지막 날)는 예약 가능")
    void lastDayOfPeriod() {
        Space space = saveSpace(branch, "방P");
        LocalDate lastDay = LocalDate.now(KST).plusDays(27);

        Reservation reservation = reservationService.create(memberId, space.getId(),
                at(lastDay, 14), at(lastDay, 15), 2, null);

        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.PENDING_PAYMENT);
    }

    @Test
    @DisplayName("28일 뒤 -> RESERVATION_PERIOD_EXCEEDED")
    void overPeriod() {
        Space space = saveSpace(branch, "방Q");
        LocalDate overDay = LocalDate.now(KST).plusDays(28);

        assertError(() -> reservationService.create(memberId, space.getId(),
                        at(overDay, 14), at(overDay, 15), 2, null),
                ReservationErrorCode.RESERVATION_PERIOD_EXCEEDED);
    }

    // ===== 남은 예약이 있으면 막기 =====

    @Test
    @DisplayName("지점에 남은 예약이 있으면 ACTIVE_RESERVATION_EXISTS")
    void branchHasReservation() {
        Space space = saveSpace(branch, "방R");
        reservationService.create(memberId, space.getId(), at(14), at(15), 2, null);

        assertError(() -> reservationService.ensureNoActiveReservationsInBranch(branch.getId()),
                ReservationErrorCode.ACTIVE_RESERVATION_EXISTS);
    }

    @Test
    @DisplayName("방에 남은 예약이 있으면 ACTIVE_RESERVATION_EXISTS")
    void spaceHasReservation() {
        Space space = saveSpace(branch, "방S");
        reservationService.create(memberId, space.getId(), at(14), at(15), 2, null);

        assertError(() -> reservationService.ensureNoActiveReservationsInSpace(space.getId()),
                ReservationErrorCode.ACTIVE_RESERVATION_EXISTS);
    }

    @Test
    @DisplayName("예약이 있는 날은 막고, 없는 날은 통과")
    void dateHasReservation() {
        Space space = saveSpace(branch, "방T");
        reservationService.create(memberId, space.getId(), at(14), at(15), 2, null);

        assertError(() -> reservationService.ensureNoActiveReservationsOnDate(branch.getId(), tomorrow),
                ReservationErrorCode.ACTIVE_RESERVATION_EXISTS);
        assertThatCode(() -> reservationService.ensureNoActiveReservationsOnDate(
                branch.getId(), tomorrow.plusDays(1)))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("취소한 예약만 있으면 통과")
    void canceledReservationDoesNotBlock() {
        Space space = saveSpace(branch, "방U");
        Reservation reservation = reservationService.create(memberId, space.getId(),
                at(14), at(15), 2, null);
        reservationService.cancelMyReservation(reservation.getId(), memberId);

        assertThatCode(() -> reservationService.ensureNoActiveReservationsInBranch(branch.getId()))
                .doesNotThrowAnyException();
    }

    // ===== 결제 대기 제한 =====

    @Test
    @DisplayName("결제 대기 3개까지 가능, 4번째는 PENDING_LIMIT_EXCEEDED, 취소하면 다시 가능")
    void pendingLimit() {
        Space space = saveSpace(branch, "방V");
        Reservation first = reservationService.create(memberId, space.getId(), at(10), at(11), 2, null);
        reservationService.create(memberId, space.getId(), at(11), at(12), 2, null);
        reservationService.create(memberId, space.getId(), at(12), at(13), 2, null);

        assertError(() -> reservationService.create(memberId, space.getId(),
                        at(13), at(14), 2, null),
                ReservationErrorCode.PENDING_LIMIT_EXCEEDED);

        reservationService.cancelMyReservation(first.getId(), memberId);

        assertThatCode(() -> reservationService.create(memberId, space.getId(),
                at(13), at(14), 2, null))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("결제 시간이 지난 예약은 개수에서 제외")
    void expiredPendingNotCounted() {
        Space space = saveSpace(branch, "방W");
        reservationService.create(memberId, space.getId(), at(10), at(11), 2, null);
        reservationService.create(memberId, space.getId(), at(11), at(12), 2, null);
        reservationService.create(memberId, space.getId(), at(12), at(13), 2, null);

        // 이 회원의 결제 대기 예약을 모두 만료시킴
        jdbcTemplate.update("update reservation set expires_at = now() - interval '1 minute' "
                + "where member_id = ?", memberId);

        assertThatCode(() -> reservationService.create(memberId, space.getId(),
                at(13), at(14), 2, null))
                .doesNotThrowAnyException();
    }

    // ===== 도우미 =====

    // 내일(한국 시간) hour시 정각
    private OffsetDateTime at(int hour) {
        return at(tomorrow, hour);
    }

    // 원하는 날짜(한국 시간) hour시 정각
    private OffsetDateTime at(LocalDate date, int hour) {
        return date.atTime(hour, 0).atZone(KST).toOffsetDateTime();
    }

    // 내일 24:00 = 모레 00:00
    private OffsetDateTime midnight() {
        return tomorrow.plusDays(1).atStartOfDay(KST).toOffsetDateTime();
    }

    private Branch saveBranch(String name) {
        return branchDataAccess.save(Branch.create(name, "서울시 테스트구",
                null, new BigDecimal("37.5000000"), new BigDecimal("127.0000000")));
    }

    private Space saveSpace(Branch target, String name) {
        return spaceDataAccess.saveAndFlush(Space.create(target, name, CAPACITY, PRICE_HOUR));
    }

    // 테스트 지점에 휴무일 등록 (테스트 끝나면 되돌려짐)
    private void saveHoliday(LocalDate date) {
        jdbcTemplate.update("insert into branch_holiday (branch_id, holiday_date) values (?, ?)",
                branch.getId(), date);
    }

    // 특정 날짜 요일의 영업시간 바꾸기
    private void setHours(LocalDate date, LocalTime open, LocalTime close, boolean closed) {
        BranchOperatingHour hour = branchOperatingHourDataAccess
                .findByBranch_IdAndDayOfWeek(branch.getId(), (short) date.getDayOfWeek().getValue())
                .orElseThrow();
        hour.updateHours(open, close, closed);
        branchOperatingHourDataAccess.saveAndFlush(hour);
    }

    private void assertError(ThrowingCallable call, ReservationErrorCode errorCode) {
        assertThatThrownBy(call)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(errorCode);
    }
}