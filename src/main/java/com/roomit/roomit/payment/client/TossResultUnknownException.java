package com.roomit.roomit.payment.client;

public class TossResultUnknownException extends RuntimeException {
    public TossResultUnknownException(Throwable cause) {
        super("토스의 처리 결과를 확인하지 못했습니다.", cause);
    }
}
