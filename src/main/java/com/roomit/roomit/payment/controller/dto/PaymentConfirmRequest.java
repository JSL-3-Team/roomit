package com.roomit.roomit.payment.controller.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record PaymentConfirmRequest(@NotBlank String paymentKey,
                                    @NotBlank String orderId,
                                    @NotNull @Positive Long amount) {

}
