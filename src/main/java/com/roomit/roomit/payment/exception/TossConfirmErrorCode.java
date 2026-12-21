package com.roomit.roomit.payment.exception;

import com.roomit.roomit.global.exception.ErrorCode;
import org.springframework.http.HttpStatus;

// 토스가 알려 준 거절 이유를 손님에게 그대로 전달
public record TossConfirmErrorCode(String message) implements ErrorCode {

    @Override
    public HttpStatus getStatus() {
        return HttpStatus.BAD_REQUEST;
    }

    @Override
    public String getMessage() {
        return message;
    }
}