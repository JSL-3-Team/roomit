package com.roomit.roomit.branch.exception;

import com.roomit.roomit.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum BranchOperatingHourErrorCode implements ErrorCode {
    BRANCH_NOT_FOUND(HttpStatus.NOT_FOUND, "지점을 찾을 수 없습니다."),
    INVALID_OPERATING_HOURS(HttpStatus.BAD_REQUEST, "영업시간을 확인해 주세요.");

    private final HttpStatus status;
    private final String message;
}