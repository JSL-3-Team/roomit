package com.roomit.roomit.payment.service;

import com.roomit.roomit.payment.client.TossPaymentsClient;
import com.roomit.roomit.payment.controller.dto.PaymentConfirmRequest;
import com.roomit.roomit.payment.domain.Payment;
import com.roomit.roomit.payment.domain.PaymentStatus;
import com.roomit.roomit.payment.repository.PaymentRepository;
import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.domain.ReservationStatus;
import com.roomit.roomit.reservation.repository.ReservationRepository;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

@Disabled("로컬 DB의 예약 1번이 필요한 수동 확인용")
@SpringBootTest
@Transactional
class PaymentServiceTests {

    @Autowired PaymentService paymentService;
    @Autowired PaymentRepository paymentRepository;
    @Autowired ReservationRepository reservationRepository;
    @MockitoBean TossPaymentsClient tossPaymentsClient;

    @Test
    @DisplayName("결제를 승인하면 결제는 완료, 예약은 확정이 된다")
    void confirm_confirmsReservation_whenPaymentApproved() {
        // 1. 준비: 결제 대기 예약과 결제 만들기
        Long spaceId = reservationRepository.findById(1L).orElseThrow().getSpaceId();
        OffsetDateTime startAt = OffsetDateTime.now().plusDays(30);
        Reservation reservation = reservationRepository.save(Reservation.createPending(
                1L, spaceId, startAt, startAt.plusHours(2), 2, null, 10000L, 20000L));
        paymentRepository.save(new Payment(
                "test-order-1", reservation.getId(), 1L, 20000L, reservation.getExpiresAt()));

        // 가짜 토스: 무엇을 보내든 "승인 성공"이라고 대답
        given(tossPaymentsClient.confirm(any(), any(), any())).willReturn("""
                {"method":"간편결제","approvedAt":"2026-12-17T16:40:00+09:00","easyPay":{"provider":"토스페이"}}
                """);

        // 2. 실행: 진짜 승인 코드 부르기
        paymentService.confirm(new PaymentConfirmRequest("test-payment-key", "test-order-1", 20000L));

        // 3. 확인: 둘 다 바뀌었나?
        assertThat(paymentRepository.findByOrderId("test-order-1").orElseThrow().getStatus())
                .isEqualTo(PaymentStatus.DONE);
        assertThat(reservationRepository.findById(reservation.getId()).orElseThrow().getStatus())
                .isEqualTo(ReservationStatus.CONFIRMED);
    }
}