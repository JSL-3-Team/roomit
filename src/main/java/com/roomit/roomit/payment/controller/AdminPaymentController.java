package com.roomit.roomit.payment.controller;

import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.payment.controller.dto.AdminPaymentSummaryResponse;
import com.roomit.roomit.payment.controller.dto.PaymentCancelRequest;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.List;

@Tag(name = "결제 관리 (관리자)", description = "관리자용 결제 조회, 결제 취소(환불) API")
@RestController
@RequestMapping("/api/admin/payments")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class AdminPaymentController {
    private final PaymentService paymentService;
    private final PaymentLockManager paymentLockManager;

    @Operation(summary = "예약별 결제 조회 (관리자)",
            description = "예약 번호 목록을 받아 예약마다 대표 결제 하나(orderId, status, amount)를 돌려줍니다. "
                    + "승인된 결제를 먼저 고르고, 결제가 없는 예약은 결과에 없습니다. 예: ?reservationIds=1,2,3")
    @GetMapping
    public ResponseEntity<ApiResponse<List<AdminPaymentSummaryResponse>>> findPaymentsByReservations(
            @RequestParam(name = "reservationIds") List<Long> reservationIds) {
        List<AdminPaymentSummaryResponse> data = paymentService.findPaymentsByReservations(reservationIds);
        return ResponseEntity.status(HttpStatus.OK).body(
                new ApiResponse<>(HttpStatus.OK, "결제 조회에 성공했습니다.", data));
    }

    @Operation(summary = "결제 취소 (관리자)",
            description = "회원·24시간 기한 상관없이 완료된 결제를 전액 환불하고 예약을 취소합니다.")
    @PostMapping("/cancel")
    public ResponseEntity<ApiResponse<Void>> cancel(@Valid @RequestBody PaymentCancelRequest request) {
        // 1 락 집기: 사용자 환불과 같은 키라서 동시에 눌러도 한 번만 환불됨
        String lockKey = "payment:cancel:lock:" + request.orderId();
        String token = paymentLockManager.tryLock(lockKey, Duration.ofSeconds(60));
        if (token == null) {
            throw new BusinessException(PaymentErrorCode.ALREADY_PROCESSING);
        }
        try {
            // 2 서비스에 환불 맡기기
            paymentService.cancelByAdmin(request);
            // 3 성공 응답
            return ResponseEntity.status(HttpStatus.OK).body(
                    new ApiResponse<>(HttpStatus.OK, "결제 취소에 성공했습니다.", null));
        } finally {
            paymentLockManager.unlock(lockKey, token);
        }
    }
}
