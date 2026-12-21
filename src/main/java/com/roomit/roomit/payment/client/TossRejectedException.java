package com.roomit.roomit.payment.client;

import lombok.Getter;

// 토스가 요청을 거절함 (돈이 나가지 않음)
@Getter
public class TossRejectedException extends RuntimeException{

    private final String code;

    public TossRejectedException(String code, String message) {
        super(message);
        this.code = code;
    }
}
