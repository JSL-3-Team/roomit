package com.roomit.roomit.payment.client.dto;

import java.time.OffsetDateTime;
import java.util.List;

public record TossCancelResponse(List<Cancel> cancels) {

    public record Cancel(String transactionKey,
                         Long cancelAmount,
                         OffsetDateTime canceledAt) {
    }
}