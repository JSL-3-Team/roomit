package com.roomit.roomit.test.exception;

import com.roomit.roomit.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum TestErrorCode implements ErrorCode {
    TEST_NOT_FOUND(HttpStatus.NOT_FOUND, "테스트 데이터를 찾을 수 없습니다.");

    private final HttpStatus status;
    private final String message;
}
