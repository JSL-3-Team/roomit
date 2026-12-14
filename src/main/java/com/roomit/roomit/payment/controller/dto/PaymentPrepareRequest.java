package com.roomit.roomit.payment.controller.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record PaymentPrepareRequest(
        @NotNull @Positive Long reservationId,
        @NotNull @Positive Long memberId
) {
}
