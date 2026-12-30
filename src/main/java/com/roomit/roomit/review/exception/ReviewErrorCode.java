package com.roomit.roomit.review.exception;

import com.roomit.roomit.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ReviewErrorCode implements ErrorCode {

    // 리뷰 작성
    RESERVATION_NOT_FOUND(HttpStatus.NOT_FOUND, "리뷰를 작성할 예약을 찾을 수 없습니다."),
    REVIEW_NOT_ALLOWED(HttpStatus.CONFLICT, "이용이 끝난 예약에만 리뷰를 작성할 수 있습니다."),
    REVIEW_PERIOD_PASSED(HttpStatus.CONFLICT, "리뷰 작성 기간(이용 후 5일)이 지났습니다."),
    REVIEW_ALREADY_EXISTS(HttpStatus.CONFLICT, "이미 리뷰를 작성한 예약입니다."),

    // 리뷰 수정
    REVIEW_EDIT_PERIOD_PASSED(HttpStatus.CONFLICT, "리뷰 수정 기간(작성 후 5일)이 지났습니다."),

    // 리뷰 조회·삭제
    REVIEW_NOT_FOUND(HttpStatus.NOT_FOUND, "리뷰를 찾을 수 없습니다."),

    // 리뷰 사진
    INVALID_REVIEW_IMAGE(HttpStatus.BAD_REQUEST, "비어 있지 않은 JPEG, PNG 또는 WebP 사진을 선택해 주세요."),
    REVIEW_IMAGE_LIMIT_EXCEEDED(HttpStatus.BAD_REQUEST, "리뷰 사진은 최대 5장까지 올릴 수 있습니다."),
    REVIEW_IMAGE_NOT_FOUND(HttpStatus.NOT_FOUND, "리뷰 사진을 찾을 수 없습니다."),

    // 리뷰 댓글
    COMMENT_LIMIT_EXCEEDED(HttpStatus.CONFLICT, "댓글은 리뷰 하나에 3개까지만 작성할 수 있습니다."),
    COMMENT_NOT_ALLOWED(HttpStatus.FORBIDDEN, "리뷰 작성자와 해당 지점 관리자만 댓글을 작성할 수 있습니다."),
    COMMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "댓글을 찾을 수 없습니다.");

    private final HttpStatus status;
    private final String message;
}