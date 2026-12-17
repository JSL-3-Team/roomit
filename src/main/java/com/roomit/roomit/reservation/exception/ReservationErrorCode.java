package com.roomit.roomit.reservation.exception;

import com.roomit.roomit.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ReservationErrorCode implements ErrorCode {

    INVALID_TIME_RANGE(HttpStatus.BAD_REQUEST, "예약 시간이 올바르지 않습니다."),
    INVALID_TIME_UNIT(HttpStatus.BAD_REQUEST, "예약은 정각 단위로만 가능합니다."),
    PAST_RESERVATION_TIME(HttpStatus.BAD_REQUEST, "지난 시간은 예약할 수 없습니다."),
    SPACE_NOT_FOUND(HttpStatus.NOT_FOUND, "스터디룸을 찾을 수 없습니다."),
    RESERVATION_NOT_FOUND(HttpStatus.NOT_FOUND, "예약을 찾을 수 없습니다."),
    RESERVATION_TIME_CONFLICT(HttpStatus.CONFLICT, "이미 예약된 시간입니다.");

    private final HttpStatus status;
    private final String message;
}