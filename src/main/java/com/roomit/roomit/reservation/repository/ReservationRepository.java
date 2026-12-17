package com.roomit.roomit.reservation.repository;

import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.domain.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;

public interface ReservationRepository extends JpaRepository<Reservation, Long>,
        JpaSpecificationExecutor<Reservation> {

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

    // 만료 시각이 지난 결제 대기 예약을 한 번에 만료로 변경 (스케줄러용)
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Reservation r
            set r.status = :expired
            where r.status = :pending
              and r.expiresAt <= :now
            """)
    int expireOverdue(@Param("pending") ReservationStatus pending,
                      @Param("expired") ReservationStatus expired,
                      @Param("now") OffsetDateTime now);
}