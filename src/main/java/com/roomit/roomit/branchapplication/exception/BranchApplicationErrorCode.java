package com.roomit.roomit.branchapplication.exception;

import com.roomit.roomit.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum BranchApplicationErrorCode implements ErrorCode {

    // 이미 BRANCH_ADMIN이거나 ADMIN인 회원이 신청한 경우
    USER_ROLE_REQUIRED(HttpStatus.CONFLICT, "일반 회원만 지점 관리자를 신청할 수 있습니다."),
    APPLICATION_ALREADY_PENDING(HttpStatus.CONFLICT, "이미 심사 중인 신청이 있습니다."),
    BRANCH_NOT_FOUND(HttpStatus.NOT_FOUND, "신청할 지점을 찾을 수 없습니다."),
    BRANCH_ALREADY_MANAGED(HttpStatus.CONFLICT, "이미 담당자가 있는 지점입니다."),

    // 승인·거절
    APPLICATION_NOT_FOUND(HttpStatus.NOT_FOUND, "신청을 찾을 수 없습니다."),
    APPLICATION_ALREADY_PROCESSED(HttpStatus.CONFLICT, "이미 처리된 신청입니다."),
    // 신청한 뒤에 탈퇴·정지됐거나 이미 관리자 권한을 받은 경우
    APPLICANT_NOT_ELIGIBLE(HttpStatus.CONFLICT, "활성 상태의 일반 회원만 승인할 수 있습니다.");

    private final HttpStatus status;
    private final String message;
}
