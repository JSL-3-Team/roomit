package com.roomit.roomit.payment.service;


import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.payment.client.TossPaymentsClient;
import com.roomit.roomit.payment.client.dto.TossConfirmResponse;
import com.roomit.roomit.payment.controller.dto.*;
import com.roomit.roomit.payment.domain.Payment;
import com.roomit.roomit.payment.domain.PaymentHistory;
import com.roomit.roomit.payment.domain.PaymentStatus;
import com.roomit.roomit.payment.exception.PaymentErrorCode;
import com.roomit.roomit.payment.repository.PaymentHistoryRepository;
import com.roomit.roomit.payment.repository.PaymentRepository;
import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.domain.ReservationStatus;
import com.roomit.roomit.reservation.service.ReservationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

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
    private final TossPaymentsClient tossPaymentsClient;
    private final JsonMapper jsonMapper;

    private final ReservationService reservationService;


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

    @Transactional
    public void confirm(PaymentConfirmRequest request) {
        // ① 결제 찾기

        Payment payment = paymentRepository.findByOrderId(request.orderId())
                .orElseThrow(() -> new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND));

        // ② 금액 비교

        if(!request.amount().equals(payment.getAmount())) {
            throw new BusinessException(PaymentErrorCode.PAYMENT_AMOUNT_MISMATCH);
        }

        if (!payment.getExpiredAt().isAfter(OffsetDateTime.now())) {
            throw new BusinessException(PaymentErrorCode.RESERVATION_NOT_PAYABLE);
        }

        // ③ 승인 시작 (startApproval)
        payment.startApproval();
        // ④ 토스 승인 요청
        String response = tossPaymentsClient.confirm(
                request.paymentKey(),
                payment.getOrderId(),
                payment.getAmount()
        );
        // ⑤ 승인 완료 (approve) + 이력
        TossConfirmResponse toss = jsonMapper.readValue(response, TossConfirmResponse.class);

        String easyPayProvider = (toss.easyPay() != null) ? toss.easyPay().provider() : null;

        payment.approve(
                request.paymentKey(),
                toss.method(),
                easyPayProvider,
                toss.approvedAt(),
                response
        );

        PaymentHistory startedHistory =
                new PaymentHistory(payment.getId(), PaymentStatus.READY, PaymentStatus.IN_PROGRESS, "PAYMENT_APPROVAL_STARTED", null);
        paymentHistoryRepository.save(startedHistory);

        PaymentHistory approvedHistory =
                new PaymentHistory(payment.getId(), PaymentStatus.IN_PROGRESS, PaymentStatus.DONE, "PAYMENT_APPROVAL_APPROVED", null);
        paymentHistoryRepository.save(approvedHistory);

        reservationService.confirm(payment.getReservationId());

    }
    @Transactional
    public void fail(PaymentFailRequest request) {
        // ① 결제 찾기
        Payment payment = paymentRepository.findByOrderId(request.orderId())
                .orElseThrow(() -> new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND));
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
