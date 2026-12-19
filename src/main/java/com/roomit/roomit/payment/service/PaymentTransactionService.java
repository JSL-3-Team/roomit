package com.roomit.roomit.payment.service;


import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.payment.client.dto.TossCancelResponse;
import com.roomit.roomit.payment.client.dto.TossConfirmResponse;
import com.roomit.roomit.payment.controller.dto.PaymentConfirmRequest;
import com.roomit.roomit.payment.domain.Payment;
import com.roomit.roomit.payment.domain.PaymentCancel;
import com.roomit.roomit.payment.domain.PaymentHistory;
import com.roomit.roomit.payment.domain.PaymentStatus;
import com.roomit.roomit.payment.exception.PaymentErrorCode;
import com.roomit.roomit.payment.repository.PaymentCancelRepository;
import com.roomit.roomit.payment.repository.PaymentHistoryRepository;
import com.roomit.roomit.payment.repository.PaymentRepository;
import com.roomit.roomit.reservation.service.ReservationCancelResult;
import com.roomit.roomit.reservation.service.ReservationConfirmResult;
import com.roomit.roomit.reservation.service.ReservationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentTransactionService {
    private final PaymentRepository paymentRepository;
    private final PaymentHistoryRepository paymentHistoryRepository;
    private final ReservationService reservationService;
    private final PaymentCancelRepository paymentCancelRepository;

    // 첫 번째 묶음: 확인하고 IN_PROGRESS로 저장
    @Transactional
    public void startConfirm(Long memberId, PaymentConfirmRequest request) {
        //1 결제 찾기
        Payment payment = paymentRepository.findByOrderId(request.orderId())
                .orElseThrow(() -> new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND));
        payment.validateOwner(memberId);

        // 2 금액과 결제 시간 확인
        if (!request.amount().equals(payment.getAmount())) {
            throw new BusinessException(PaymentErrorCode.PAYMENT_AMOUNT_MISMATCH);
        }
        if (!payment.getExpiredAt().isAfter(OffsetDateTime.now())) {
            throw new BusinessException(PaymentErrorCode.RESERVATION_NOT_PAYABLE);
        }
        // 3 승인 시작 + 이력
        payment.startApproval();
        paymentHistoryRepository.save(new PaymentHistory(payment.getId(), PaymentStatus.READY, PaymentStatus.IN_PROGRESS, "PAYMENT_APPROVAL_STARTED", null));
    }

    // 두 번째 묶음 결제 DONE + 예약 확정을 같이 저장
    @Transactional
    public boolean completeConfirm(PaymentConfirmRequest request, TossConfirmResponse toss, String response) {
        //1 결제 다시 찾기
        Payment payment = paymentRepository.findByOrderId(request.orderId())
                .orElseThrow(() -> new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND));
        // 2 승인 완료 + 이력
        String easyPayProvider = (toss.easyPay() != null) ? toss.easyPay().provider() : null;
        payment.approve(request.paymentKey(), toss.method(), easyPayProvider, toss.approvedAt(), response);
        paymentHistoryRepository.save(new PaymentHistory(payment.getId(), PaymentStatus.IN_PROGRESS, PaymentStatus.DONE, "PAYMENT_APPROVAL_APPROVED", null));
        // 3 예약 확정
        ReservationConfirmResult result = reservationService.confirm(payment.getReservationId());
        if(!result.isSuccess()) {
            log.warn("결제는 됐지만 예약 확정 실패: reservationId={}, result={}", payment.getReservationId(), result);
        }
        return result.isSuccess();
    }

    // 토스가 승인을 거절함: FAILED로 저장
    @Transactional
    public void failConfirm(String orderId, String code, String message) {
        // 1 결제 다시 찾기
        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND));
        // 2 실패 처리
        payment.fail(code, message);
        // 3 이력 저장
        paymentHistoryRepository
                .save(new PaymentHistory(payment.getId(),
                        PaymentStatus.IN_PROGRESS, PaymentStatus.FAILED,
                        "PAYMENT_APPROVAL_FAILED", message));
    }

    // 환불 시작 : CANCEL_IN_PROGRESS로 저장하고 결제키 돌려주기
    @Transactional
    public String startCancel(String orderId) {
        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND));
        payment.startCancel();
        paymentHistoryRepository.save(new PaymentHistory(payment.getId(),
                PaymentStatus.DONE, PaymentStatus.CANCEL_IN_PROGRESS, "PAYMENT_CANCEL_STARTED", null));

        return payment.getPaymentKey();
    }

    // 환불 완료: 결제 CANCELED + 환불 기록 + 예약 취소를 같이 저장
    // cancelReservation: 손님이 취소하면 true, 자동 환불이면 false (자동 환불은 확정된 예약이 없음)
    @Transactional
    public void completeCancel(String orderId, TossCancelResponse.Cancel tossCancel,
                               String cancelReason, String response, boolean cancelReservation) {
        // 1 결제 다시 찾기
        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND));
        // 2 환불 완료 + 환불 기록 + 이력
        payment.cancel();
        paymentCancelRepository.save(new PaymentCancel(payment.getId(), tossCancel.transactionKey(),
                tossCancel.cancelAmount(), cancelReason, tossCancel.canceledAt(), response));
        paymentHistoryRepository.save(new PaymentHistory(payment.getId(),
                PaymentStatus.CANCEL_IN_PROGRESS, PaymentStatus.CANCELED, "PAYMENT_CANCELED", cancelReason));
        // 3 예약 취소
        if (cancelReservation) {
            ReservationCancelResult result = reservationService.cancel(payment.getReservationId());
            if (!result.isSuccess()) {
                log.error("환불은 됐지만 예약 취소 실패: reservationId={}, result={}", payment.getReservationId(), result);
            }
        }
    }

    // 토스가 환불을 거절함: 결제를 DONE으로 되돌리고, 거절 이유는 이력에 저장
    @Transactional
    public void failCancel(String orderId, String code, String message) {
        // 1 결제 다시 찾기
        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND));
        // 2 결제 완료 상태로 되돌리기
        payment.failCancel();
        // 3 이력 저장
        paymentHistoryRepository.save(new PaymentHistory(payment.getId(),
                PaymentStatus.CANCEL_IN_PROGRESS, PaymentStatus.DONE, "PAYMENT_CANCEL_FAILED", code + ": " + message));
    }

}
