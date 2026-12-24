package com.roomit.roomit.payment.controller.dto;

import com.roomit.roomit.payment.domain.Payment;

public record PaymentPrepareResponse(
        String orderId,
        Long amount
) {

    public static PaymentPrepareResponse from (Payment payment) {
        return new PaymentPrepareResponse(payment.getOrderId(), payment.getAmount());
    }

}
