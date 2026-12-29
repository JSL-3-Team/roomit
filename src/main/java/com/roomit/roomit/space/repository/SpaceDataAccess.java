package com.roomit.roomit.space.repository;

import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.domain.ReservationStatus;
import com.roomit.roomit.space.domain.Space;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SpaceDataAccess extends JpaRepository<Space, Long> {
    List<Space> findAllByBranch_IdAndDeletedAtIsNull(Long branchId);

    Optional<Space> findByIdAndDeletedAtIsNull(Long id);

    // 삭제할 공간을 잠근다. 예약 생성도 같은 공간을 잠그므로, 삭제와 예약이 동시에 처리되지 않는다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Space s where s.id = :spaceId and s.deletedAt is null")
    Optional<Space> lockActiveSpace(@Param("spaceId") Long spaceId);

    // 지점을 삭제할 때 그 지점의 공간을 모두 잠근다. 항상 ID 순서로 잠가 교착 상태를 피한다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Space s where s.branch.id = :branchId and s.deletedAt is null order by s.id")
    List<Space> lockActiveSpacesInBranch(@Param("branchId") Long branchId);

    // 공간에 남은 예약이 있는지 확인한다. 날짜 제한 없이 아래 두 가지를 본다.
    // 1) 이용이 아직 끝나지 않은 확정 예약 (지금 이용 중인 예약 포함)
    // 2) 결제 시간이 남은 결제 대기 예약
    @Query("""
            select count(r) > 0 from Reservation r
            where r.spaceId = :spaceId
              and ((r.status = com.roomit.roomit.reservation.domain.ReservationStatus.CONFIRMED and r.endAt > :now)
                or (r.status = com.roomit.roomit.reservation.domain.ReservationStatus.PENDING_PAYMENT and r.expiresAt > :now))
            """)
    boolean existsRemainingReservation(@Param("spaceId") Long spaceId, @Param("now") OffsetDateTime now);

    // 지점의 모든 공간에 남은 예약이 있는지 같은 기준으로 확인한다. 먼저 삭제된 공간의 예약도 포함한다.
    @Query("""
            select count(r) > 0 from Reservation r
            where r.spaceId in (select s.id from Space s where s.branch.id = :branchId)
              and ((r.status = com.roomit.roomit.reservation.domain.ReservationStatus.CONFIRMED and r.endAt > :now)
                or (r.status = com.roomit.roomit.reservation.domain.ReservationStatus.PENDING_PAYMENT and r.expiresAt > :now))
            """)
    boolean existsRemainingReservationInBranch(@Param("branchId") Long branchId, @Param("now") OffsetDateTime now);

    // 선택한 날짜에 겹치는 결제 진행 중 또는 확정된 예약을 찾음.
    @Query("""
            select r from Reservation r
            where r.spaceId = :spaceId
              and r.status in :statuses
              and r.startAt < :endAt
              and r.endAt > :startAt
            order by r.startAt
            """)
    List<Reservation> findReservationsOverlapping(
            @Param("spaceId") Long spaceId,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endAt") OffsetDateTime endAt,
            @Param("statuses") Collection<ReservationStatus> statuses);
}
