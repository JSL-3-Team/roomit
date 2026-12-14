package com.roomit.roomit.payment.controller.dto;

import jakarta.validation.constraints.NotBlank;

public record PaymentFailRequest(@NotBlank String orderId,
                                 @NotBlank String code,
                                 String message) {
}
