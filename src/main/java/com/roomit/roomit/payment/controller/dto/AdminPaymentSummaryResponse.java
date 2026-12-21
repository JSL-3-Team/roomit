package com.roomit.roomit.payment.controller.dto;

import com.roomit.roomit.payment.domain.Payment;
import com.roomit.roomit.payment.domain.PaymentStatus;

// 관리자 예약 화면용 결제 요약: 어느 예약의 결제인지 + 환불에 필요한 orderId
public record AdminPaymentSummaryResponse(
        Long reservationId,
        String orderId,
        PaymentStatus status,
        Long amount
) {
    public static AdminPaymentSummaryResponse from(Payment payment) {
        return new AdminPaymentSummaryResponse(
                payment.getReservationId(),
                payment.getOrderId(),
                payment.getStatus(),
                payment.getAmount()
        );
    }
}
