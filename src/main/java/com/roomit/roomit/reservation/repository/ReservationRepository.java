package com.roomit.roomit.reservation.repository;

import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.domain.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.Collection;

public interface ReservationRepository extends JpaRepository<Reservation, Long>,
        JpaSpecificationExecutor<Reservation> {

    @Query("""
            select count(r) > 0 from Reservation r
            where r.spaceId = :spaceId
              and r.status in :statuses
              and r.startAt < :endAt
              and r.endAt > :startAt
            """)
    boolean existsOverlapping(@Param("spaceId") Long spaceId,
                              @Param("startAt") OffsetDateTime startAt,
                              @Param("endAt") OffsetDateTime endAt,
                              @Param("statuses") Collection<ReservationStatus> statuses);
}