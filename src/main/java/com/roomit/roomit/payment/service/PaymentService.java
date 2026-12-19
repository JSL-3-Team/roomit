package com.roomit.roomit.payment.service;


import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.payment.client.TossPaymentsClient;
import com.roomit.roomit.payment.client.TossRejectedException;
import com.roomit.roomit.payment.client.dto.TossCancelResponse;
import com.roomit.roomit.payment.client.dto.TossConfirmResponse;
import com.roomit.roomit.payment.controller.dto.*;
import com.roomit.roomit.payment.domain.Payment;
import com.roomit.roomit.payment.domain.PaymentHistory;
import com.roomit.roomit.payment.domain.PaymentStatus;
import com.roomit.roomit.payment.exception.PaymentErrorCode;
import com.roomit.roomit.payment.exception.TossConfirmErrorCode;
import com.roomit.roomit.payment.repository.PaymentCancelRepository;
import com.roomit.roomit.payment.repository.PaymentHistoryRepository;
import com.roomit.roomit.payment.repository.PaymentRepository;
import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.domain.ReservationStatus;
import com.roomit.roomit.reservation.service.ReservationCancelResult;
import com.roomit.roomit.reservation.service.ReservationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PaymentService {



    private static final List<PaymentStatus> ACTIVE_STATUSES= List.of(
            PaymentStatus.READY,
            PaymentStatus.IN_PROGRESS,
            PaymentStatus.DONE,
            PaymentStatus.CANCEL_IN_PROGRESS
    );


    private final PaymentRepository paymentRepository;
    private final PaymentHistoryRepository paymentHistoryRepository;
    private final PaymentCancelRepository paymentCancelRepository;
    private final TossPaymentsClient tossPaymentsClient;
    private final JsonMapper jsonMapper;

    private final ReservationService reservationService;
    private final PaymentTransactionService paymentTransactionService;

    @Transactional
    public PaymentPrepareResponse prepare(Long memberId, PaymentPrepareRequest request) {
        Reservation reservation = reservationService.findMyReservation(request.reservationId(), memberId);
        Long amount = reservation.getTotalPrice();

        if(reservation.getStatus() != ReservationStatus.PENDING_PAYMENT || !reservation.getExpiresAt()
                .isAfter(OffsetDateTime.now())) {
            throw new BusinessException(PaymentErrorCode.RESERVATION_NOT_PAYABLE);
        }

        Optional<Payment> activePayment =  paymentRepository.findByReservationIdAndStatusIn(request.reservationId(), ACTIVE_STATUSES);

        if(activePayment.isPresent()) {
            Payment existingPayment = activePayment.get();

            if (existingPayment.getStatus() != PaymentStatus.READY) {
                throw new BusinessException(PaymentErrorCode.PAYMENT_ALREADY_EXISTS);

            }
            if (existingPayment.getExpiredAt().isAfter(OffsetDateTime.now())) {
                return PaymentPrepareResponse.from(existingPayment);
            }
        }

        String orderId = UUID.randomUUID().toString();

        OffsetDateTime expiredAt = reservation.getExpiresAt();
        Payment payment = new Payment(orderId, request.reservationId(), memberId, amount, expiredAt);

        paymentRepository.save(payment);

        PaymentHistory history = new PaymentHistory(payment.getId(), null, PaymentStatus.READY, "PAYMENT_PREPARED", null);
        paymentHistoryRepository.save(history);



        return PaymentPrepareResponse.from(payment);
    }
    // 토스 호출은 트랜잭션 밖에서, 저장은 PaymentTransactionService에서
    @Transactional(propagation = Propagation.SUPPORTS)
    public boolean confirm(Long memberId, PaymentConfirmRequest request) {
        // ① 승인 시작 저장 (IN_PROGRESS)
        paymentTransactionService.startConfirm(memberId, request);

        // ② 토스 승인 요청
        String response;
        try {
            response = tossPaymentsClient.confirm(request.paymentKey(), request.orderId(), request.amount());
        } catch (TossRejectedException e) {
            // 거절: FAILED로 저장하고 이유 알려 주기
            paymentTransactionService.failConfirm(request.orderId(), e.getCode(), e.getMessage());
            throw new BusinessException(new TossConfirmErrorCode(e.getMessage()));
        }

        // ③ 승인 완료 저장 (DONE + 예약 확정)
        TossConfirmResponse toss = jsonMapper.readValue(response, TossConfirmResponse.class);
        boolean confirmed = paymentTransactionService.completeConfirm(request, toss, response);

        // ④ 예약 확정에 실패했으면 자동 환불
        if (!confirmed) {
            refund(request.orderId(), "예약 확정 실패로 인한 자동 환불");
        }
        return confirmed;
    }

    @Transactional
    public void fail(Long memberId, PaymentFailRequest request) {
        // ① 결제 찾기
        Payment payment = paymentRepository.findByOrderId(request.orderId())
                .orElseThrow(() -> new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND));
        payment.validateOwner(memberId);
        // ② 바뀌기 전 상태 기억해 두기

        PaymentStatus beforeStatus = payment.getStatus();  

        // ③ 실패 처리
        payment.fail(request.code(), request.message());

        // ④ 이력 저장

        PaymentHistory failedHistory =
                new PaymentHistory(payment.getId(), beforeStatus, PaymentStatus.FAILED, "PAYMENT_FAILED", request.message());
        paymentHistoryRepository.save(failedHistory);
    }

    @Transactional
    public void cancel(Long memberId, PaymentCancelRequest request) {
        // 1 결제 찾기
        Payment payment = paymentRepository.findByOrderId(request.orderId())
                .orElseThrow(() -> new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND));
        // 2 내 결제인지 확인
        payment.validateOwner(memberId);
        // 3 취소 기한(이용 시작 24시간 전)이 지났는지 확인
        Reservation reservation = reservationService.findById(payment.getReservationId());
        OffsetDateTime cancelDeadline = reservation.getStartAt().minusHours(24);
        if(cancelDeadline.isBefore(OffsetDateTime.now())) {
            throw new BusinessException(PaymentErrorCode.CANCEL_PERIOD_EXPIRED);
        }


        refund(request.orderId(), request.cancelReason());
        // 9 예약 취소
        ReservationCancelResult result = reservationService.cancel(payment.getReservationId());
        if (!result.isSuccess()) {
            log.error("환불은 됐지만 예약 취소 실패: reservationId={}, result= {}",
                    payment.getReservationId(), result);
        }

    }
    private void refund(String orderId, String cancelReason) {
        // 1 환불 시작 저장
        String paymentKey = paymentTransactionService.startCancel(orderId);

        // 2 토스에 환불 요청
        String response = tossPaymentsClient.cancel(paymentKey, cancelReason);
        TossCancelResponse toss = jsonMapper.readValue(response, TossCancelResponse.class);

        // 3 환불 완료 저장
        paymentTransactionService.completeCancel(orderId, toss.cancels().get(0), cancelReason, response);
    }


    @Transactional
    public int expireOverduePayments() {
        List<Payment> overduePayments = paymentRepository
                .findAllByStatusAndExpiredAtBefore(PaymentStatus.READY, OffsetDateTime.now());
        for (Payment payment : overduePayments) {
            payment.expire();

            PaymentHistory expiredHistory = new PaymentHistory(payment.getId(), PaymentStatus.READY,
                    PaymentStatus.EXPIRED, "PAYMENT_EXPIRED", null);


            paymentHistoryRepository.save(expiredHistory);

        }
        return overduePayments.size();

    }

    public List<PaymentResponse> findMyPayments(Long memberId) {
        List<Payment> payments = paymentRepository.findAllByMemberIdOrderByCreatedAtDesc(memberId);

        List<PaymentResponse> responses = new ArrayList<>();

        for (Payment payment : payments) {
            responses.add(PaymentResponse.from(payment));
        }

        return responses;
    }


}
