package com.roomit.roomit.payment.client.dto;

import java.time.OffsetDateTime;

public record TossConfirmResponse(String method,
                                  OffsetDateTime approvedAt,
                                  EasyPay easyPay) {
    public record EasyPay(String provider) {

    }
}
