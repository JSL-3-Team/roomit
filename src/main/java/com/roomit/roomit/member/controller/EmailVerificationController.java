package com.roomit.roomit.member.controller;

import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.member.controller.dto.EmailSendRequest;
import com.roomit.roomit.member.controller.dto.EmailSendResponse;
import com.roomit.roomit.member.controller.dto.EmailVerifyRequest;
import com.roomit.roomit.member.controller.dto.EmailVerifyResponse;
import com.roomit.roomit.member.repository.EmailVerificationRepository;
import com.roomit.roomit.member.service.EmailVerificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "이메일 인증", description = "이메일 인증 관련 api")
@RestController
@RequestMapping("/api/member/email")
@RequiredArgsConstructor
public class EmailVerificationController {

    private final EmailVerificationService emailVerificationService;

    @Operation(
            summary = "이메일 인증번호 발송",
            description = "인증번호는 3분간 유효하며, 30초 이후 재발송 가능, 시간당 최대 5회"
    )
    @PostMapping("/send")
    public ApiResponse<EmailSendResponse> send(@Valid @RequestBody EmailSendRequest request) {
        emailVerificationService.send(request.email());
        return new ApiResponse<>(HttpStatus.OK, "인증 메일을 발송했습니다.",
                new EmailSendResponse(EmailVerificationRepository.CODE_TTL_SECONDS,
                        EmailVerificationRepository.RESEND_SECONDS));
    }

    @Operation(
            summary = "이메일 인증번호 검증",
            description = "인증번호 검증은 최대 5회 시도 가능, 인증 성공 시 10분간 유효한 인증 토큰을 발급."
    )
    @PostMapping("/verify")
    public ApiResponse<EmailVerifyResponse> verify(@Valid @RequestBody EmailVerifyRequest request) {
        String token = emailVerificationService.verify(request.email(), request.code());
        return new ApiResponse<>(HttpStatus.OK, "이메일 인증에 성공했습니다.",
                new EmailVerifyResponse(token, EmailVerificationRepository.VERIFIED_TTL_SECONDS));
    }
}
