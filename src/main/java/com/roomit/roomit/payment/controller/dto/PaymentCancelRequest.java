package com.roomit.roomit.payment.controller.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PaymentCancelRequest(
        @NotBlank String orderId,
        @NotBlank @Size(max = 200) String cancelReason
) {

}
