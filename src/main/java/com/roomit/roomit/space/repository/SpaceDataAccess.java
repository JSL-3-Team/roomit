package com.roomit.roomit.space.repository;

import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.domain.ReservationStatus;
import com.roomit.roomit.space.domain.Space;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SpaceDataAccess extends JpaRepository<Space, Long> {
    List<Space> findAllByBranch_IdAndDeletedAtIsNull(Long branchId);

    Optional<Space> findByIdAndDeletedAtIsNull(Long id);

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
