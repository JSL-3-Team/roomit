package com.roomit.roomit.payment.controller;

import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.payment.controller.dto.*;
import com.roomit.roomit.payment.service.PaymentService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/user/payments")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class PaymentController {
    private final PaymentService paymentService;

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


    @PostMapping("/prepare")
    public ResponseEntity<ApiResponse<PaymentPrepareResponse>> prepare(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody PaymentPrepareRequest request) {
        Long memberId = Long.parseLong(jwt.getSubject());
        PaymentPrepareResponse data = paymentService.prepare(memberId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(HttpStatus.CREATED, "결제 준비에 성공했습니다.", data));
    }

    @PostMapping("/confirm")
    public ResponseEntity<ApiResponse<Void>> confirm(@Valid @RequestBody PaymentConfirmRequest request){
        paymentService.confirm(request);
        return ResponseEntity.status(HttpStatus.OK).body(
                new ApiResponse<>(HttpStatus.OK, "결제 승인에 성공했습니다.", null));
    }


    @PostMapping("/fail")
    public ResponseEntity<ApiResponse<Void>> fail(@Valid @RequestBody PaymentFailRequest request){
        paymentService.fail(request);
        return ResponseEntity.status(HttpStatus.OK).body(
                new ApiResponse<>(HttpStatus.OK, "결제 실패 처리가 완료되었습니다.", null));
    }

}