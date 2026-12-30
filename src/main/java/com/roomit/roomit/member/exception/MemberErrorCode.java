package com.roomit.roomit.member.exception;

import com.roomit.roomit.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum MemberErrorCode implements ErrorCode {
    EMAIL_ALREADY_EXISTS(HttpStatus.CONFLICT, "이미 사용 중인 이메일입니다."),
    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "회원을 찾을 수 없습니다."),
    LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "로그인할 수 없습니다. 이메일과 비밀번호를 확인해 주세요."),
    AUTHENTICATION_REQUIRED(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "다시 로그인해 주세요."),
    REFRESH_TOKEN_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "토큰 서비스를 사용할 수 없습니다. 잠시 후 다시 시도해 주세요."),
    INVALID_PASSWORD(HttpStatus.BAD_REQUEST, "비밀번호는 8자 이상, UTF-8 기준 72바이트 이하이며 특수문자를 최소 1개 포함해야 합니다."),
    CURRENT_PASSWORD_MISMATCH(HttpStatus.BAD_REQUEST, "현재 비밀번호가 일치하지 않습니다."),
    NEW_PASSWORD_SAME_AS_CURRENT(HttpStatus.BAD_REQUEST, "새 비밀번호는 현재 비밀번호와 달라야 합니다."),
    EMAIL_SEND_LIMIT(HttpStatus.TOO_MANY_REQUESTS, "인증 메일 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요."),
    PASSWORD_RESET_LIMIT(HttpStatus.TOO_MANY_REQUESTS, "비밀번호 재설정 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요."),
    EMAIL_CODE_EXPIRED(HttpStatus.BAD_REQUEST, "인증번호가 없거나 만료되었습니다. 다시 발급해 주세요."),
    EMAIL_CODE_MISMATCH(HttpStatus.BAD_REQUEST, "인증번호가 일치하지 않습니다."),
    EMAIL_ATTEMPTS_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "인증 시도 횟수를 초과했습니다. 인증번호를 다시 발급해 주세요."),
    EMAIL_NOT_VERIFIED(HttpStatus.BAD_REQUEST, "이메일 인증이 필요하거나 인증 정보가 만료되었습니다."),
    PASSWORD_RESET_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "비밀번호 재설정 서비스를 사용할 수 없습니다. 잠시 후 다시 시도해 주세요."),
    EMAIL_SEND_FAILED(HttpStatus.SERVICE_UNAVAILABLE, "인증 메일을 발송할 수 없습니다. 잠시 후 다시 시도해 주세요."),
    PASSWORD_RESET_EMAIL_FAILED(HttpStatus.SERVICE_UNAVAILABLE, "임시 비밀번호 이메일을 발송할 수 없습니다. 잠시 후 다시 시도해 주세요."),
    EMAIL_VERIFICATION_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "이메일 인증 서비스를 사용할 수 없습니다. 잠시 후 다시 시도해 주세요.");

    private final HttpStatus status;
    private final String message;
}
