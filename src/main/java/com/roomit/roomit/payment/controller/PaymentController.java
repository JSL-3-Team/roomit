package com.roomit.roomit.payment.controller;

import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.payment.controller.dto.*;
import com.roomit.roomit.payment.exception.PaymentErrorCode;
import com.roomit.roomit.payment.lock.PaymentLockManager;
import com.roomit.roomit.payment.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.List;


@Tag(name = "결제", description = "결제 준비, 승인, 실패 처리, 취소 및 내역 조회 API")
@RestController
@RequestMapping("/api/user/payments")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class PaymentController {
    private final PaymentService paymentService;
    private final PaymentLockManager paymentLockManager;

    @Operation(summary = "내 결제 내역 조회")
    @GetMapping
    public ResponseEntity<ApiResponse<List<PaymentResponse>>> findMyPayments(
            @AuthenticationPrincipal Jwt jwt) {
        // ① 회원 번호 꺼내기
        Long memberId = Long.parseLong(jwt.getSubject());

        // ② 서비스에서 결제 목록 받기
        List<PaymentResponse> data = paymentService.findMyPayments(memberId);

        return ResponseEntity.status(HttpStatus.OK)
                .body(new ApiResponse<>(HttpStatus.OK, "결제 내역 조회에 성공했습니다.", data));
    }


    @Operation(summary = "결제 준비")
    @PostMapping("/prepare")
    public ResponseEntity<ApiResponse<PaymentPrepareResponse>> prepare(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody PaymentPrepareRequest request) {
        Long memberId = Long.parseLong(jwt.getSubject());
        String lockKey = "payment:prepare:lock:" + request.reservationId();
        String token = paymentLockManager.tryLock(lockKey, Duration.ofSeconds(10));
        if (token == null) {
            throw new BusinessException(PaymentErrorCode.ALREADY_PROCESSING);
        }
        try {
            PaymentPrepareResponse data = paymentService.prepare(memberId, request);
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(new ApiResponse<>(HttpStatus.CREATED, "결제 준비에 성공했습니다.", data));
        } finally {
            paymentLockManager.unlock(lockKey, token);
        }
    }

    @Operation(summary = "결제 승인")
    @PostMapping("/confirm")
    public ResponseEntity<ApiResponse<Void>> confirm(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody PaymentConfirmRequest request){
        Long memberId = Long.parseLong(jwt.getSubject());
        String lockKey = "payment:confirm:lock:" + request.orderId();
        String token = paymentLockManager.tryLock(lockKey, Duration.ofSeconds(60));
        if (token == null) {
            throw new BusinessException(PaymentErrorCode.ALREADY_PROCESSING);
        }
        try {
            boolean confirmed = paymentService.confirm(memberId, request);
            if (!confirmed) {
                throw new BusinessException(PaymentErrorCode.PAYMENT_AUTO_REFUNDED);
            }
            return ResponseEntity.status(HttpStatus.OK).body(
                    new ApiResponse<>(HttpStatus.OK, "결제 승인에 성공했습니다.", null));
        } finally {
            paymentLockManager.unlock(lockKey, token);
        }
    }


    @Operation(summary = "결제 실패 처리")
    @PostMapping("/fail")
    public ResponseEntity<ApiResponse<Void>> fail(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody PaymentFailRequest request){
        Long memberId = Long.parseLong(jwt.getSubject());
        paymentService.fail(memberId, request);
        return ResponseEntity.status(HttpStatus.OK).body(
                new ApiResponse<>(HttpStatus.OK, "결제 실패 처리가 완료되었습니다.", null));
    }

    @Operation(summary = "결제 취소", description = "이용 시작 24시간 전까지 본인의 결제를 전액 환불하고 예약을 취소합니다.")
    @PostMapping("/cancel")
    public ResponseEntity<ApiResponse<Void>> cancel(@AuthenticationPrincipal Jwt jwt,
                                                    @Valid @RequestBody PaymentCancelRequest request) {
        // ① 회원 번호 꺼내기
        Long memberId = Long.parseLong(jwt.getSubject());
        // 2 락 집기
        String lockKey = "payment:cancel:lock:" + request.orderId();
        String token = paymentLockManager.tryLock(lockKey, Duration.ofSeconds(60));
        if (token == null) {
            throw new BusinessException(PaymentErrorCode.ALREADY_PROCESSING);
        }
        try {
            // 3 서비스에 환불 맡기기
            paymentService.cancel(memberId, request);
            // 4 성공 응답
            return ResponseEntity.status(HttpStatus.OK).body(
                    new ApiResponse<>(HttpStatus.OK, "결제 취소에 성공했습니다.", null));
        } finally {
            paymentLockManager.unlock(lockKey, token);
        }
    }

}