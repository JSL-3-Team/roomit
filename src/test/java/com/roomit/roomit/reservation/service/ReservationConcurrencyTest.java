package com.roomit.roomit.reservation.service;

import com.roomit.roomit.branch.domain.Branch;
import com.roomit.roomit.branch.domain.BranchOperatingHour;
import com.roomit.roomit.branch.repository.BranchDataAccess;
import com.roomit.roomit.branch.repository.BranchOperatingHourDataAccess;
import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.member.repository.MemberRepository;
import com.roomit.roomit.reservation.exception.ReservationErrorCode;
import com.roomit.roomit.space.domain.Space;
import com.roomit.roomit.space.repository.SpaceDataAccess;
import com.roomit.roomit.support.TestData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

// 동시에 여러 명이 예약할 때 같은 시간 예약이 하나만 생기는지 확인
// - 여러 스레드가 각자 트랜잭션을 커밋해야 잠금을 서로 기다리므로 @Transactional을 붙이지 않음
// - 그래서 만든 데이터는 @AfterEach에서 직접 지움
@SpringBootTest
class ReservationConcurrencyTest {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final int THREADS = 10;   // 동시에 예약하는 사람 수 (DB 연결 기본 개수 10개에 맞춤)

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
    private final List<Long> spaceIds = new ArrayList<>();
    private LocalDate tomorrow;

    @Autowired
    private MemberRepository memberRepository;

    private Long memberId;
    private final List<Long> memberIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        memberId = saveMember();
        // 테스트용 지점 + 월~일 09:00~22:00 영업시간 (진짜로 저장됨 → @AfterEach에서 지움)
        branch = branchDataAccess.save(Branch.create("동시성 테스트 지점", "서울시 테스트구",
                null, new BigDecimal("37.5000000"), new BigDecimal("127.0000000")));
        for (short day = 1; day <= 7; day++) {
            branchOperatingHourDataAccess.save(BranchOperatingHour.create(
                    branch, day, LocalTime.of(9, 0), LocalTime.of(22, 0), false));
        }
        tomorrow = LocalDate.now(KST).plusDays(1);
    }

    @AfterEach
    void tearDown() {
        // 만든 순서의 반대로 지움 (예약 → 방 → 영업시간 → 지점 → 회원)
        for (Long spaceId : spaceIds) {
            jdbcTemplate.update("delete from reservation where space_id = ?", spaceId);
            jdbcTemplate.update("delete from space where space_id = ?", spaceId);
        }
        jdbcTemplate.update("delete from branch_operating_hour where branch_id = ?", branch.getId());
        jdbcTemplate.update("delete from branch where branch_id = ?", branch.getId());
        for (Long id : memberIds) {
            jdbcTemplate.update("delete from member where member_id = ?", id);
        }
    }

    @Test
    @DisplayName("10명이 같은 방, 같은 시간을 동시에 예약 -> 1명만 성공, 9명은 RESERVATION_TIME_CONFLICT")
    void sameRoomSameTime() throws InterruptedException {
        Long spaceId = saveSpace("방A");

        Result result = runAtOnce(THREADS, i -> reservationService.create(
                memberId, spaceId, at(19), at(21), 2, null));

        assertThat(result.success.get()).isEqualTo(1);
        assertThat(result.conflict.get()).isEqualTo(THREADS - 1);
        assertThat(result.unexpected).isEmpty();
        assertThat(countReservations(spaceId)).isEqualTo(1);   // DB에도 딱 1개
    }

    @Test
    @DisplayName("10명이 같은 방, 일부만 겹치는 시간을 동시에 예약 -> 1명만 성공")
    void sameRoomOverlappingTime() throws InterruptedException {
        Long spaceId = saveSpace("방B");

        // 짝수 번째 사람은 19~21시, 홀수 번째 사람은 20~22시 (20~21시가 겹침)
        Result result = runAtOnce(THREADS, i -> {
            int start = (i % 2 == 0) ? 19 : 20;
            reservationService.create(memberId, spaceId, at(start), at(start + 2), 2, null);
        });

        assertThat(result.success.get()).isEqualTo(1);
        assertThat(result.conflict.get()).isEqualTo(THREADS - 1);
        assertThat(result.unexpected).isEmpty();
        assertThat(countReservations(spaceId)).isEqualTo(1);
    }

    @Test
    @DisplayName("서로 다른 방을 같은 시간에 동시에 예약 -> 전부 성공 (방마다 따로 잠금)")
    void differentRoomsSameTime() throws InterruptedException {
        List<Long> rooms = new ArrayList<>();
        List<Long> members = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            rooms.add(saveSpace("방C" + i));
            // 한 사람은 결제 대기 3개까지라서, 방마다 다른 회원이 예약
            members.add(saveMember());
        }

        Result result = runAtOnce(THREADS, i -> reservationService.create(
                members.get(i), rooms.get(i), at(19), at(21), 2, null));

        assertThat(result.success.get()).isEqualTo(THREADS);
        assertThat(result.conflict.get()).isZero();
        assertThat(result.unexpected).isEmpty();
    }

    // ===== 도우미 =====

    // 결과 모음: 성공 수, 시간 겹침 실패 수, 그 밖의 예상 못 한 에러
    private static class Result {
        final AtomicInteger success = new AtomicInteger();
        final AtomicInteger conflict = new AtomicInteger();
        final List<Throwable> unexpected = Collections.synchronizedList(new ArrayList<>());
    }

    // i번째 사람이 할 일
    private interface Task {
        void run(int i);
    }

    // threads명이 "준비 → 동시에 출발"해서 task를 실행하고, 결과를 모아서 돌려줌
    private Result runAtOnce(int threads, Task task) throws InterruptedException {
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);   // 전원 준비됐는지
        CountDownLatch start = new CountDownLatch(1);         // 출발 신호
        CountDownLatch done = new CountDownLatch(threads);    // 전원 끝났는지
        Result result = new Result();

        for (int i = 0; i < threads; i++) {
            int index = i;
            executor.submit(() -> {
                ready.countDown();
                try {
                    start.await();                 // 출발 신호까지 대기
                    task.run(index);
                    result.success.incrementAndGet();
                } catch (BusinessException e) {
                    if (e.getErrorCode() == ReservationErrorCode.RESERVATION_TIME_CONFLICT) {
                        result.conflict.incrementAndGet();
                    } else {
                        result.unexpected.add(e);
                    }
                } catch (Throwable e) {
                    result.unexpected.add(e);
                } finally {
                    done.countDown();
                }
            });
        }

        ready.await();       // 전원 준비될 때까지
        start.countDown();   // 동시에 출발!
        done.await(30, TimeUnit.SECONDS);
        executor.shutdown();
        return result;
    }

    // 테스트용 회원 - 지울 목록에도 추가
    private Long saveMember() {
        Long id = TestData.saveMember(memberRepository);
        memberIds.add(id);
        return id;
    }

    // 테스트용 방 (4인실, 시간당 15,000원) - 지울 목록에도 추가
    private Long saveSpace(String name) {
        Space space = spaceDataAccess.saveAndFlush(Space.create(branch, name, 4, 15000L));
        spaceIds.add(space.getId());
        return space.getId();
    }

    // 내일(한국 시간) hour시 정각
    private OffsetDateTime at(int hour) {
        return tomorrow.atTime(hour, 0).atZone(KST).toOffsetDateTime();
    }

    // 그 방의 예약 개수 (DB에서 직접 셈)
    private int countReservations(Long spaceId) {
        Integer count = jdbcTemplate.queryForObject(
                "select count(*) from reservation where space_id = ?", Integer.class, spaceId);
        return count == null ? 0 : count;
    }
}