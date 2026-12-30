package com.roomit.roomit.branch.exception;

import com.roomit.roomit.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum BranchErrorCode implements ErrorCode {

    BRANCH_NOT_FOUND(HttpStatus.NOT_FOUND, "지점을 찾을 수 없습니다."),
    BRANCH_IMAGE_NOT_FOUND(HttpStatus.NOT_FOUND, "지점 사진을 찾을 수 없습니다."),
    INVALID_BRANCH_IMAGE(HttpStatus.BAD_REQUEST, "비어 있지 않은 JPEG, PNG, GIF 또는 WebP 사진을 선택해 주세요."),
    INVALID_BRANCH_SEARCH(HttpStatus.BAD_REQUEST, "거리 검색에는 올바른 위도와 경도가 필요합니다."),
    ADDRESS_NOT_FOUND(HttpStatus.BAD_REQUEST, "카카오 주소 검색 결과가 없습니다. 주소를 확인해 주세요."),
    KAKAO_ADDRESS_LOOKUP_FAILED(HttpStatus.BAD_GATEWAY, "카카오 주소 검색에 실패했습니다."),
    INVALID_HOLIDAY_RANGE(HttpStatus.BAD_REQUEST, "휴무일 조회 기간이 올바르지 않습니다."),
    HOLIDAY_ALREADY_EXISTS(HttpStatus.CONFLICT, "해당 날짜는 이미 휴무일로 등록되어 있습니다."),
    HOLIDAY_NOT_FOUND(HttpStatus.NOT_FOUND, "휴무일을 찾을 수 없습니다."),
    BRANCH_ADMIN_REQUIRED(HttpStatus.FORBIDDEN, "해당 지점의 지점 관리자만 관리할 수 있습니다."),
    // 담당자로 지정하려는 회원이 없거나, 활성 상태의 BRANCH_ADMIN이 아닌 경우
    INVALID_BRANCH_ADMIN_MEMBER(HttpStatus.BAD_REQUEST, "활성 상태의 지점 관리자(BRANCH_ADMIN) 회원만 지정할 수 있습니다."),
    // 한 회원은 한 지점만 담당할 수 있으므로, 이미 담당 지점이 있는 경우
    BRANCH_ADMIN_ALREADY_ASSIGNED(HttpStatus.CONFLICT, "해당 회원은 이미 다른 지점의 담당자입니다."),
    // 지점 관리자가 폐업으로 바꾸거나, 폐업한 지점을 다시 열려는 경우
    TERMINATION_ADMIN_ONLY(HttpStatus.FORBIDDEN, "폐업 처리와 해제는 전체 관리자만 할 수 있습니다."),
    // 승인 대기 중인 지점의 상태를 지점 관리자가 바꾸려는 경우
    BRANCH_APPROVAL_PENDING(HttpStatus.FORBIDDEN, "승인 대기 중인 지점입니다. 전체 관리자가 승인한 뒤에 변경할 수 있습니다."),
    // 이미 승인된 지점을 승인 대기로 되돌리려는 경우
    CANNOT_CHANGE_TO_PENDING(HttpStatus.BAD_REQUEST, "승인 대기 상태로는 변경할 수 없습니다.");

    private final HttpStatus status;
    private final String message;
}
