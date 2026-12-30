package com.roomit.roomit.reservation.repository;

import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.domain.ReservationStatus;
import com.roomit.roomit.reservation.service.dto.ReservationState;
import com.roomit.roomit.reservation.service.dto.ReservedTimeSlot;
import com.roomit.roomit.space.domain.Space;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

public interface ReservationRepository extends JpaRepository<Reservation, Long>,
        JpaSpecificationExecutor<Reservation> {

    // 예약 생성 전에 공간(방) 행을 잠그면서 조회 (동시성 제어, 비관적 락)
    // - SQL: select ... from space where ... for update
    // - 같은 방을 예약하려는 다른 요청은 이 트랜잭션이 끝날 때까지 기다림
    //   → 같은 방 예약은 한 명씩 차례로 "겹침 검사 → 저장"을 하게 됨
    // - 다른 방 예약은 서로 기다리지 않음 (방마다 따로 잠금)
    // - 팀원 파일(SpaceDataAccess)을 건드리지 않으려고 예약 쪽에 둠
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select s from Space s
            where s.id = :spaceId
              and s.deletedAt is null
            """)
    Optional<Space> findSpaceForUpdate(@Param("spaceId") Long spaceId);

    // 지점의 모든 방을 잠금 (폐점·삭제·휴무일 등록 중에 새 예약이 끼어들지 못하게)
    // id 순서로 잠가서 서로 기다리다 멈추는 상황(교착)을 줄임
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select s from Space s
            where s.branch.id = :branchId
              and s.deletedAt is null
            order by s.id
            """)
    List<Space> findBranchSpacesForUpdate(@Param("branchId") Long branchId);

    // 지점에 남아 있는 예약이 있는지
    // 남은 예약 = 아직 안 끝났고, 확정 또는 (결제 대기이면서 만료 전)
    @Query("""
            select count(r) > 0 from Reservation r, Space s
            where r.spaceId = s.id
              and s.branch.id = :branchId
              and r.endAt > :now
              and (r.status = :confirmed
                   or (r.status = :pending and r.expiresAt > :now))
            """)
    boolean existsActiveInBranch(@Param("branchId") Long branchId,
                                 @Param("confirmed") ReservationStatus confirmed,
                                 @Param("pending") ReservationStatus pending,
                                 @Param("now") OffsetDateTime now);

    // 방에 남아 있는 예약이 있는지
    @Query("""
            select count(r) > 0 from Reservation r
            where r.spaceId = :spaceId
              and r.endAt > :now
              and (r.status = :confirmed
                   or (r.status = :pending and r.expiresAt > :now))
            """)
    boolean existsActiveInSpace(@Param("spaceId") Long spaceId,
                                @Param("confirmed") ReservationStatus confirmed,
                                @Param("pending") ReservationStatus pending,
                                @Param("now") OffsetDateTime now);

    // 지점의 특정 기간(from ~ to)에 남아 있는 예약이 있는지 (휴무일 등록용)
    @Query("""
            select count(r) > 0 from Reservation r, Space s
            where r.spaceId = s.id
              and s.branch.id = :branchId
              and r.startAt < :to
              and r.endAt > :from
              and r.endAt > :now
              and (r.status = :confirmed
                   or (r.status = :pending and r.expiresAt > :now))
            """)
    boolean existsActiveInBranchBetween(@Param("branchId") Long branchId,
                                        @Param("from") OffsetDateTime from,
                                        @Param("to") OffsetDateTime to,
                                        @Param("confirmed") ReservationStatus confirmed,
                                        @Param("pending") ReservationStatus pending,
                                        @Param("now") OffsetDateTime now);

    // 같은 방에서 시간이 겹치고, 시간을 막고 있는 예약이 있는지
    // 시간을 막는 예약 = 확정 또는 (결제 대기이면서 아직 만료 전)
    @Query("""
            select count(r) > 0 from Reservation r
            where r.spaceId = :spaceId
              and r.startAt < :endAt
              and r.endAt > :startAt
              and (r.status = :confirmed
                   or (r.status = :pending and r.expiresAt > :now))
            """)
    boolean existsOverlapping(@Param("spaceId") Long spaceId,
                              @Param("startAt") OffsetDateTime startAt,
                              @Param("endAt") OffsetDateTime endAt,
                              @Param("confirmed") ReservationStatus confirmed,
                              @Param("pending") ReservationStatus pending,
                              @Param("now") OffsetDateTime now);

    // 기간(from ~ to) 안에 걸쳐 있는, 시간을 막고 있는 예약의 시작/종료 시간 (시작 시간 순)
    @Query("""
            select new com.roomit.roomit.reservation.service.dto.ReservedTimeSlot(r.startAt, r.endAt)
            from Reservation r
            where r.spaceId = :spaceId
              and r.startAt < :to
              and r.endAt > :from
              and (r.status = :confirmed
                   or (r.status = :pending and r.expiresAt > :now))
            order by r.startAt
            """)
    List<ReservedTimeSlot> findReservedTimeSlots(@Param("spaceId") Long spaceId,
                                                 @Param("from") OffsetDateTime from,
                                                 @Param("to") OffsetDateTime to,
                                                 @Param("confirmed") ReservationStatus confirmed,
                                                 @Param("pending") ReservationStatus pending,
                                                 @Param("now") OffsetDateTime now);

    // 예약의 현재 상태와 결제 만료 시각만 DB에서 바로 읽기 (확정·취소 실패 이유 판단용)
    @Query("""
            select new com.roomit.roomit.reservation.service.dto.ReservationState(r.status, r.expiresAt)
            from Reservation r
            where r.id = :id
            """)
    Optional<ReservationState> findStateById(@Param("id") Long id);

    // 만료 시각이 지난 결제 대기 예약을 한 번에 만료로 변경 (스케줄러용)
    // 스케줄러가 혼자 실행하는 트랜잭션이라 영속성 컨텍스트를 비워도 영향 없음
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Reservation r
            set r.status = :expired,
                r.updatedAt = :now
            where r.status = :pending
              and r.expiresAt <= :now
            """)
    int expireOverdue(@Param("pending") ReservationStatus pending,
                      @Param("expired") ReservationStatus expired,
                      @Param("now") OffsetDateTime now);

    // 이용 시간이 끝난 확정 예약을 한 번에 이용 완료로 변경 (스케줄러용)
    // 스케줄러가 혼자 실행하는 트랜잭션이라 영속성 컨텍스트를 비워도 영향 없음
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Reservation r
            set r.status = :completed,
                r.updatedAt = :now
            where r.status = :confirmed
              and r.endAt <= :now
            """)
    int completeFinished(@Param("confirmed") ReservationStatus confirmed,
                         @Param("completed") ReservationStatus completed,
                         @Param("now") OffsetDateTime now);

    // 결제 대기 중이고 아직 만료 전인 예약만 확정으로 변경 (결제 완료 후 호출)
    // 반환값: 바뀐 줄 수 (1 = 확정 성공, 0 = 조건에 안 맞음)
    // 결제 쪽 트랜잭션 안에서 불리므로 영속성 컨텍스트를 비우지 않음 (clearAutomatically 없음)
    @Modifying(flushAutomatically = true)
    @Query("""
            update Reservation r
            set r.status = :confirmed,
                r.updatedAt = :now
            where r.id = :id
              and r.status = :pending
              and r.expiresAt > :now
            """)
    int confirmIfPending(@Param("id") Long id,
                         @Param("pending") ReservationStatus pending,
                         @Param("confirmed") ReservationStatus confirmed,
                         @Param("now") OffsetDateTime now);

    // 결제 대기 예약 취소 (사용자, 관리자용)
    // 조건: 결제 대기 + 결제 시간 만료 전 + 이용 시작 전
    @Modifying(flushAutomatically = true)
    @Query("""
            update Reservation r
            set r.status = :canceled,
                r.canceledAt = :now,
                r.updatedAt = :now
            where r.id = :id
              and r.status = :pending
              and r.expiresAt > :now
              and r.startAt > :now
            """)
    int cancelPending(@Param("id") Long id,
                      @Param("pending") ReservationStatus pending,
                      @Param("canceled") ReservationStatus canceled,
                      @Param("now") OffsetDateTime now);

    // 확정 예약 취소 (결제 쪽에서 환불 완료 후 호출)
    // 조건: 확정 상태 (환불이 이미 끝났으므로 시간 조건 없음)
    // 결제 쪽 트랜잭션 안에서 불리므로 영속성 컨텍스트를 비우지 않음 (clearAutomatically 없음)
    @Modifying(flushAutomatically = true)
    @Query("""
            update Reservation r
            set r.status = :canceled,
                r.canceledAt = :now,
                r.updatedAt = :now
            where r.id = :id
              and r.status = :confirmed
            """)
    int cancelConfirmed(@Param("id") Long id,
                        @Param("confirmed") ReservationStatus confirmed,
                        @Param("canceled") ReservationStatus canceled,
                        @Param("now") OffsetDateTime now);

    // 그 지점이 해당 날짜를 임시/지정 휴무일로 등록했는지 확인 (branch_holiday 테이블)
    @Query(value = """
            select exists(
                select 1 from branch_holiday
                where branch_id = :branchId
                  and holiday_date = :date)
            """, nativeQuery = true)
    boolean isBranchHoliday(@Param("branchId") Long branchId,
                            @Param("date") LocalDate date);

    // 회원의 결제 대기 예약 수 (아직 만료 전인 것만)
    long countByMemberIdAndStatusAndExpiresAtAfter(Long memberId,
                                                   ReservationStatus status,
                                                   OffsetDateTime now);
}