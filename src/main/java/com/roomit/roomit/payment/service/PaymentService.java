package com.roomit.roomit.payment.service;


import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.payment.client.TossPaymentsClient;
import com.roomit.roomit.payment.client.TossRejectedException;
import com.roomit.roomit.payment.client.TossResultUnknownException;
import com.roomit.roomit.payment.client.dto.TossCancelResponse;
import com.roomit.roomit.payment.client.dto.TossConfirmResponse;
import com.roomit.roomit.payment.controller.dto.*;
import com.roomit.roomit.payment.domain.Payment;
import com.roomit.roomit.payment.domain.PaymentHistory;
import com.roomit.roomit.payment.domain.PaymentStatus;
import com.roomit.roomit.payment.exception.PaymentErrorCode;
import com.roomit.roomit.payment.exception.TossConfirmErrorCode;
import com.roomit.roomit.payment.repository.PaymentHistoryRepository;
import com.roomit.roomit.payment.repository.PaymentRepository;
import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.domain.ReservationStatus;
import com.roomit.roomit.reservation.service.ReservationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
        } catch (TossResultUnknownException e) {
            // 모름: 돈이 나갔을 수도 있으니 FAILED로 적지 않고 토스에 한 번 더 물어보기
            log.warn("토스 승인 결과를 알 수 없어 다시 조회: orderId={}", request.orderId(), e);
            response = findApprovedPayment(request.orderId());
        }

        // ③ 승인 완료 저장 (DONE + 예약 확정)
        TossConfirmResponse toss = jsonMapper.readValue(response, TossConfirmResponse.class);
        boolean confirmed = paymentTransactionService.completeConfirm(request, toss, response);

        // ④ 예약 확정에 실패했으면 자동 환불
        if (!confirmed) {
            refund(request.orderId(), "예약 확정 실패로 인한 자동 환불", false);
        }
        return confirmed;
    }

    // 승인 결과를 모를 때 토스에 다시 물어보기. 승인된 결제면 토스의 답을 돌려준다.
    private String findApprovedPayment(String orderId) {
        try {
            String response = tossPaymentsClient.findByOrderId(orderId);
            String status = jsonMapper.readValue(response, TossConfirmResponse.class).status();

            // 승인됨: 원래 흐름대로 이어서 저장
            if ("DONE".equals(status)) {
                return response;
            }
            // 승인 실패 또는 만료: 돈이 안 나간 게 확실하니 FAILED로 저장 (다시 결제할 수 있음)
            if ("ABORTED".equals(status) || "EXPIRED".equals(status)) {
                String message = "결제가 승인되지 않았습니다. 다시 시도해 주세요.";
                paymentTransactionService.failConfirm(orderId, status, message);
                throw new BusinessException(new TossConfirmErrorCode(message));
            }
            log.warn("토스에서 아직 승인 결과가 정해지지 않음: orderId={}, status={}", orderId, status);
        } catch (TossResultUnknownException e) {
            log.warn("토스 조회도 실패: orderId={}", orderId, e);
        }
        // 아직도 모름: IN_PROGRESS 그대로 두고 "확인 중"이라고 알려 주기
        throw new BusinessException(PaymentErrorCode.TOSS_API_TIMEOUT);
    }

    @Transactional
    public void fail(Long memberId, PaymentFailRequest request) {
        // ① 결제 찾기
        Payment payment = paymentRepository.findByOrderId(request.orderId())
                .orElseThrow(() -> new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND));
        payment.validateOwner(memberId);
        // 승인 중이면 막기: 토스에서 돈이 나갔을 수도 있어서 실패로 바꾸면 안 됨
        if (payment.getStatus() == PaymentStatus.IN_PROGRESS) {
            throw new BusinessException(PaymentErrorCode.ALREADY_PROCESSING);
        }
        // ② 바뀌기 전 상태 기억해 두기

        PaymentStatus beforeStatus = payment.getStatus();  

        // ③ 실패 처리
        payment.fail(request.code(), request.message());

        // ④ 이력 저장

        PaymentHistory failedHistory =
                new PaymentHistory(payment.getId(), beforeStatus, PaymentStatus.FAILED, "PAYMENT_FAILED", request.message());
        paymentHistoryRepository.save(failedHistory);
    }

    // confirm과 같은 구조: 토스 호출은 트랜잭션 밖에서, 저장은 PaymentTransactionService에서
    @Transactional(propagation = Propagation.SUPPORTS)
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
        // 4 환불하고 예약도 취소
        refund(request.orderId(), request.cancelReason(), true);
    }

    // 관리자 환불: 본인 확인·24시간 기한 없이 환불하고 예약도 취소
    // DONE 상태인지는 refund → startCancel(payment.startCancel())에서 똑같이 검사함
    @Transactional(propagation = Propagation.SUPPORTS)
    public void cancelByAdmin(PaymentCancelRequest request) {
        // 1 결제가 있는지 확인
        paymentRepository.findByOrderId(request.orderId())
                .orElseThrow(() -> new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND));
        // 2 환불하고 예약도 취소
        refund(request.orderId(), request.cancelReason(), true);
    }

    // 환불하기. 손님이 취소할 때(cancelReservation = true)와 자동 환불(false)이 같이 사용
    private void refund(String orderId, String cancelReason, boolean cancelReservation) {
        // 1 환불 시작 저장 (CANCEL_IN_PROGRESS)
        String paymentKey = paymentTransactionService.startCancel(orderId);

        // 2 토스에 환불 요청
        String response;
        try {
            response = tossPaymentsClient.cancel(paymentKey, cancelReason);
        } catch (TossRejectedException e) {
            // 거절: 돈이 안 돌아갔으니 DONE으로 되돌리고 이유 저장
            log.error("토스가 환불을 거절함: orderId={}, code={}, message={}", orderId, e.getCode(), e.getMessage());
            paymentTransactionService.failCancel(orderId, e.getCode(), e.getMessage());
            throw new BusinessException(PaymentErrorCode.TOSS_CANCEL_FAILED);
        } catch (TossResultUnknownException e) {
            // 모름: 환불됐을 수도 있으니 되돌리지 않고 토스에 한 번 더 물어보기
            log.warn("토스 환불 결과를 알 수 없어 다시 조회: orderId={}", orderId, e);
            response = findCanceledPayment(orderId);
        }

        // 3 환불 완료 저장 (CANCELED + 환불 기록 + 예약 취소)
        TossCancelResponse toss = jsonMapper.readValue(response, TossCancelResponse.class);
        paymentTransactionService.completeCancel(
                orderId, toss.cancels().get(0), cancelReason, response, cancelReservation);
    }

    // 환불 결과를 모를 때 토스에 다시 물어보기. 환불된 결제면 토스의 답을 돌려준다.
    private String findCanceledPayment(String orderId) {
        try {
            String response = tossPaymentsClient.findByOrderId(orderId);
            TossCancelResponse toss = jsonMapper.readValue(response, TossCancelResponse.class);

            // 환불 기록이 있으면 환불된 것
            if (toss.cancels() != null && !toss.cancels().isEmpty()) {
                return response;
            }
            log.warn("토스에 아직 환불 기록이 없음: orderId={}", orderId);
        } catch (TossResultUnknownException e) {
            log.warn("토스 조회도 실패: orderId={}", orderId, e);
        }
        // 아직도 모름: CANCEL_IN_PROGRESS 그대로 두고 "확인 중"이라고 알려 주기
        throw new BusinessException(PaymentErrorCode.TOSS_API_TIMEOUT);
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

    // 관리자: 예약마다 대표 결제 하나씩 찾기 (결제가 없는 예약은 결과에 없음)
    // 결제 시도가 여러 건이면 승인된 결제(approvedAt 있음)를 먼저, 없으면 가장 최근 결제
    public List<AdminPaymentSummaryResponse> findPaymentsByReservations(List<Long> reservationIds) {
        // 최신순으로 받아 두면 예약마다 처음 만나는 것이 가장 최근 결제
        List<Payment> payments = paymentRepository.findAllByReservationIdInOrderByCreatedAtDesc(reservationIds);

        Map<Long, Payment> picked = new LinkedHashMap<>();
        for (Payment payment : payments) {
            Payment current = picked.get(payment.getReservationId());
            // 아직 고른 게 없으면 가장 최근 결제를 일단 고르기
            if (current == null) {
                picked.put(payment.getReservationId(), payment);
                continue;
            }
            // 고른 게 승인 안 된 결제인데 승인된 결제가 나오면 바꾸기
            if (current.getApprovedAt() == null && payment.getApprovedAt() != null) {
                picked.put(payment.getReservationId(), payment);
            }
        }

        List<AdminPaymentSummaryResponse> responses = new ArrayList<>();
        for (Payment payment : picked.values()) {
            responses.add(AdminPaymentSummaryResponse.from(payment));
        }
        return responses;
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
