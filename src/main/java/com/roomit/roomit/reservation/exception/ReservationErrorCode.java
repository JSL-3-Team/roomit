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
    RESERVATION_PERIOD_EXCEEDED(HttpStatus.BAD_REQUEST, "예약은 오늘부터 4주 이내만 가능합니다."),
    SPACE_NOT_FOUND(HttpStatus.NOT_FOUND, "스터디룸을 찾을 수 없습니다."),
    SPACE_NOT_AVAILABLE(HttpStatus.CONFLICT, "현재 예약할 수 없는 스터디룸입니다."),
    BRANCH_NOT_AVAILABLE(HttpStatus.CONFLICT, "현재 예약할 수 없는 지점입니다."),
    HEADCOUNT_EXCEEDED(HttpStatus.BAD_REQUEST, "예약 인원이 스터디룸 수용 인원을 초과합니다."),
    BRANCH_CLOSED_DAY(HttpStatus.BAD_REQUEST, "휴무일에는 예약할 수 없습니다."),
    OUTSIDE_OPERATING_HOURS(HttpStatus.BAD_REQUEST, "영업시간 외에는 예약할 수 없습니다."),
    RESERVATION_NOT_FOUND(HttpStatus.NOT_FOUND, "예약을 찾을 수 없습니다."),
    RESERVATION_TIME_CONFLICT(HttpStatus.CONFLICT, "이미 예약된 시간입니다."),
    PENDING_LIMIT_EXCEEDED(HttpStatus.CONFLICT, "결제 대기 중인 예약은 3개까지만 가능합니다."),

    // 지점 폐점·삭제, 방 삭제, 휴무일 등록을 막을 때
    ACTIVE_RESERVATION_EXISTS(HttpStatus.CONFLICT, "남아 있는 예약이 있어 처리할 수 없습니다."),

    // 취소 관련
    RESERVATION_ALREADY_CANCELED(HttpStatus.CONFLICT, "이미 취소된 예약입니다."),
    RESERVATION_EXPIRED(HttpStatus.CONFLICT, "결제 시간이 만료된 예약입니다."),
    RESERVATION_REFUND_REQUIRED(HttpStatus.CONFLICT, "결제가 완료된 예약은 결제 취소로 진행해 주세요."),
    CANCEL_PERIOD_PASSED(HttpStatus.CONFLICT, "이용 시작 시간이 지나 취소할 수 없습니다."),
    INVALID_RESERVATION_STATUS(HttpStatus.CONFLICT, "현재 예약 상태에서는 처리할 수 없습니다.");

    private final HttpStatus status;
    private final String message;
}