package com.roomit.roomit.payment.client.dto;

import java.time.OffsetDateTime;

public record TossConfirmResponse(String status, // 토스의 결제 상태 (DONE, ABORTED 등)
                                  String method,
                                  OffsetDateTime approvedAt,
                                  EasyPay easyPay) {
    public record EasyPay(String provider) {

    }
}
