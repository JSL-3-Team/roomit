package com.roomit.roomit.space.exception;

import com.roomit.roomit.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum SpaceErrorCode implements ErrorCode {
    SPACE_NOT_FOUND(HttpStatus.NOT_FOUND, "공간을 찾을 수 없습니다."),
    SPACE_IMAGE_NOT_FOUND(HttpStatus.NOT_FOUND, "공간 사진을 찾을 수 없습니다."),
    INVALID_SPACE_IMAGE(HttpStatus.BAD_REQUEST, "비어 있지 않은 JPEG, PNG, GIF 또는 WebP 사진을 선택해 주세요."),
    SPACE_NAME_DUPLICATED(HttpStatus.CONFLICT, "해당 지점에 같은 이름의 공간이 이미 있습니다."),
    BRANCH_NOT_FOUND(HttpStatus.NOT_FOUND, "지점을 찾을 수 없습니다."),
    BRANCH_ADMIN_ACCESS_DENIED(HttpStatus.FORBIDDEN, "담당 지점의 공간만 관리할 수 있습니다."),
    // 아직 끝나지 않은 예약이 있는 공간을 삭제하려는 경우
    SPACE_HAS_RESERVATION(HttpStatus.CONFLICT, "예약이 남아 있어 공간을 삭제할 수 없습니다.");

    private final HttpStatus status;
    private final String message;
}
