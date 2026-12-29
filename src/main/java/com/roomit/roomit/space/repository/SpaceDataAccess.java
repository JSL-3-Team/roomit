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
