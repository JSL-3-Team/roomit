package com.roomit.roomit.payment.controller.dto;

import com.roomit.roomit.payment.domain.Payment;
import com.roomit.roomit.payment.domain.PaymentStatus;

import java.time.OffsetDateTime;

public record PaymentResponse(
        Long reservationId,
        String orderId,
        Long amount,
        PaymentStatus status,
        String method,
        String easyPayProvider,
        OffsetDateTime approvedAt
) {

    public static PaymentResponse from(Payment payment) {

        return new PaymentResponse(
                payment.getReservationId(),
                payment.getOrderId(),
                payment.getAmount(),
                payment.getStatus(),
                payment.getMethod(),
                payment.getEasyPayProvider(),
                payment.getApprovedAt()

        );

    }

}
