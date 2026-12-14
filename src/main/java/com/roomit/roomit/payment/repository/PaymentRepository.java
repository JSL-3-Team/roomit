package com.roomit.roomit.payment.repository;

import com.roomit.roomit.payment.domain.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {
    //TODO : 예약 엔티티가 생기면 ReservationRepository 조회로 교체 예정
    @Query(value = "SELECT total_price FROM reservation WHERE reservation_id = :reservationId",
    nativeQuery = true)
    Optional<Long> findReservationTotalPrice(@Param("reservationId") Long reservationId);
    Optional<Payment> findByOrderId(String orderId);

}
