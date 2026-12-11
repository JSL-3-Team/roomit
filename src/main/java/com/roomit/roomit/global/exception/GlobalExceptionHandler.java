package com.roomit.roomit.global.exception;

import com.roomit.roomit.global.response.ApiResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusinessException(BusinessException exception) {
        ErrorCode errorCode = exception.getErrorCode();
        return ResponseEntity.status(errorCode.getStatus())
                .body(new ApiResponse<>(errorCode.getStatus(), errorCode.getMessage(), null));
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception exception, Object body, HttpHeaders headers,
            HttpStatusCode statusCode, WebRequest request) {
        if (statusCode.is5xxServerError()) {
            log.error("Spring MVC 요청 처리 중 서버 오류가 발생했습니다.", exception);
        }

        String message = statusCode.is5xxServerError()
                ? GlobalErrorCode.INTERNAL_SERVER_ERROR.getMessage()
                : GlobalErrorCode.BAD_REQUEST.getMessage();
        for (GlobalErrorCode errorCode : GlobalErrorCode.values()) {
            if (errorCode.getStatus().value() == statusCode.value()) {
                message = errorCode.getMessage();
                break;
            }
        }

        ApiResponse<Void> response = new ApiResponse<>(statusCode.value(), message, null);
        return super.handleExceptionInternal(exception, response, headers, statusCode, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpectedException(Exception exception) {
        log.error("예상하지 못한 오류가 발생했습니다.", exception);
        GlobalErrorCode errorCode = GlobalErrorCode.INTERNAL_SERVER_ERROR;
        return ResponseEntity.status(errorCode.getStatus())
                .body(new ApiResponse<>(errorCode.getStatus(), errorCode.getMessage(), null));
    }
}
