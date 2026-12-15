package com.roomit.roomit.global.exception;

import com.roomit.roomit.global.response.ApiResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.List;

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
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<ValidationError> errors = exception.getBindingResult().getAllErrors().stream()
                .map(error -> new ValidationError(
                        error instanceof FieldError fieldError ? fieldError.getField() : null,
                        error.getCode(), error.getDefaultMessage()))
                .toList();
        GlobalErrorCode errorCode = GlobalErrorCode.VALIDATION_FAILED;
        ValidationDetails details = new ValidationDetails(errorCode.name(), errors);
        ApiResponse<ValidationDetails> response = new ApiResponse<>(status.value(), errorCode.getMessage(), details);
        return super.handleExceptionInternal(exception, response, headers, status, request);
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

    private record ValidationDetails(String code, List<ValidationError> errors) {
    }

    private record ValidationError(String field, String code, String message) {
    }
}
