package com.roomit.roomit.payment.service;


import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.payment.client.TossPaymentsClient;
import com.roomit.roomit.payment.client.dto.TossCancelResponse;
import com.roomit.roomit.payment.client.dto.TossConfirmResponse;
import com.roomit.roomit.payment.controller.dto.*;
import com.roomit.roomit.payment.domain.Payment;
import com.roomit.roomit.payment.domain.PaymentCancel;
import com.roomit.roomit.payment.domain.PaymentHistory;
import com.roomit.roomit.payment.domain.PaymentStatus;
import com.roomit.roomit.payment.exception.PaymentErrorCode;
import com.roomit.roomit.payment.repository.PaymentCancelRepository;
import com.roomit.roomit.payment.repository.PaymentHistoryRepository;
import com.roomit.roomit.payment.repository.PaymentRepository;
import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.domain.ReservationStatus;
import com.roomit.roomit.reservation.service.ReservationCancelResult;
import com.roomit.roomit.reservation.service.ReservationConfirmResult;
import com.roomit.roomit.reservation.service.ReservationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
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
    public boolean confirm(Long memberId, PaymentConfirmRequest request) {
        // ① 결제 찾기

        Payment payment = paymentRepository.findByOrderId(request.orderId())
                .orElseThrow(() -> new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND));
        payment.validateOwner(memberId);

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

        // ⑥ 예약 확정, 실패하면 자동 환불
        ReservationConfirmResult result = reservationService.confirm(payment.getReservationId());
        if(!result.isSuccess()) {
            log.warn("예약 확정 실패로 자동 환불: reservationId={}, result = {}",
                    payment.getReservationId(), result);
            Payment approvedPayment = paymentRepository.findByOrderId(request.orderId())
                    .orElseThrow(() -> new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND));

            refund(approvedPayment, "예약 확정 실패로 인한 자동 환불");
            return false;
        }

        return true;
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


        refund(payment, request.cancelReason());
        // 9 예약 취소
        ReservationCancelResult result = reservationService.cancel(payment.getReservationId());
        if (!result.isSuccess()) {
            log.error("환불은 됐지만 예약 취소 실패: reservationId={}, result= {}",
                    payment.getReservationId(), result);
        }

    }

    private void refund(Payment payment, String cancelReason) {
        // 4 환불 시작 (DONE -> CANCEL_IN_PROGRESS)
        payment.startCancel();

        // 5 토스에 환불 요청
        String response = tossPaymentsClient.cancel(payment.getPaymentKey(), cancelReason);

        // 6 토스의 답에서 환불 정보 꺼내기
        TossCancelResponse toss = jsonMapper.readValue(response, TossCancelResponse.class);
        TossCancelResponse.Cancel tossCancel = toss.cancels().get(0);

        // 7 환불 완료 및 저장
        payment.cancel();
        PaymentCancel paymentCancel = new PaymentCancel(payment.getId(),tossCancel.transactionKey(),
                tossCancel.cancelAmount(),
                cancelReason, tossCancel.canceledAt(),
                response);
        paymentCancelRepository.save(paymentCancel);

        // 8 이력 저장
        PaymentHistory cancelStartedHistory = new PaymentHistory(payment.getId(),
                PaymentStatus.DONE, PaymentStatus.CANCEL_IN_PROGRESS, "PAYMENT_CANCEL_STARTED",
                null);
        paymentHistoryRepository.save(cancelStartedHistory);

        PaymentHistory canceledHistory = new PaymentHistory(payment.getId(),
                PaymentStatus.CANCEL_IN_PROGRESS, PaymentStatus.CANCELED, "PAYMENT_CANCELED", cancelReason);
        paymentHistoryRepository.save(canceledHistory);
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
