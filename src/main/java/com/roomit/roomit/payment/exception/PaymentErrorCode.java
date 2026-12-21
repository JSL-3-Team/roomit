package com.roomit.roomit.payment.exception;

import com.roomit.roomit.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum PaymentErrorCode implements ErrorCode {
    PAYMENT_APPROVAL_NOT_ALLOWED(HttpStatus.CONFLICT, "결제 준비 상태에서만 승인을 시작할 수 있습니다."),
    PAYMENT_COMPLETION_NOT_ALLOWED(HttpStatus.CONFLICT, "승인 처리 중인 결제만 완료할 수 있습니다."),
    PAYMENT_FAIL_NOT_ALLOWED(HttpStatus.CONFLICT, "결제 준비 또는 승인 처리 중인 결제만 실패 처리할 수 있습니다."),
    PAYMENT_EXPIRE_NOT_ALLOWED(HttpStatus.CONFLICT, "결제 준비 상태에서만 만료 처리할 수 있습니다."),
    PAYMENT_CANCEL_NOT_ALLOWED(HttpStatus.CONFLICT, "결제 완료 상태에서만 취소를 시작할 수 있습니다."),
    PAYMENT_CANCEL_COMPLETION_NOT_ALLOWED(HttpStatus.CONFLICT, "취소 처리 중인 결제만 취소 완료할 수 있습니다."),
    RESERVATION_NOT_FOUND(HttpStatus.NOT_FOUND, "결제할 예약을 찾을 수 없습니다."),
    PAYMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "결제 정보를 찾을 수 없습니다."),
    PAYMENT_AMOUNT_MISMATCH(HttpStatus.BAD_REQUEST, "결제 금액이 일치하지 않습니다."),
    PAYMENT_ALREADY_EXISTS(HttpStatus.CONFLICT, "이미 진행 중이거나 완료된 결제가 있습니다."),
    RESERVATION_NOT_PAYABLE(HttpStatus.CONFLICT, "결제할 수 없는 예약입니다."),
    PAYMENT_AUTO_REFUNDED(HttpStatus.CONFLICT, "예약을 확정하지 못해 결제 금액을 환불했습니다."),
    NOT_PAYMENT_OWNER(HttpStatus.FORBIDDEN, "본인의 결제만 조회하거나 취소할 수 있습니다."),
    ALREADY_PROCESSING(HttpStatus.CONFLICT, "결제가 처리 중입니다. 잠시 후 내역을 확인해 주세요."),
    CANCEL_PERIOD_EXPIRED(HttpStatus.CONFLICT, "이용 24시간 전까지만 취소할 수 있습니다."),
    TOSS_CANCEL_FAILED(HttpStatus.BAD_GATEWAY, "결제 취소에 실패했습니다. 잠시 후 다시 시도해 주세요."),
    TOSS_API_TIMEOUT(HttpStatus.GATEWAY_TIMEOUT, "결제 결과를 확인하고 있습니다. 잠시 후 결제 내역을 확인해 주세요.");




    private final HttpStatus status;
    private final String message;
}
