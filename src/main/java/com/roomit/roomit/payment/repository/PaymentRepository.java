package com.roomit.roomit.payment.repository;

import com.roomit.roomit.payment.domain.Payment;
import com.roomit.roomit.payment.domain.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {
        Optional<Payment> findByOrderId(String orderId);
        Optional<Payment>findByReservationIdAndStatusIn(Long reservationId, List<PaymentStatus> statuses);

    List<Payment> findAllByStatusAndExpiredAtBefore(PaymentStatus status, OffsetDateTime expiredAtBefore);
    List<Payment> findAllByMemberIdOrderByCreatedAtDesc(Long memberId);
    List<Payment> findAllByReservationIdInOrderByCreatedAtDesc(List<Long> reservationIds);
}
