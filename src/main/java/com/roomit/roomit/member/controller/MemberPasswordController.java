package com.roomit.roomit.member.controller;

import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.member.controller.dto.PasswordResetRequest;
import com.roomit.roomit.member.service.PasswordResetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "회원 인증", description = "비밀번호 재설정 API")
@RestController
@RequestMapping("/api/member/password")
@RequiredArgsConstructor
public class MemberPasswordController {

    private final PasswordResetService passwordResetService;

    @Operation(
            summary = "임시 비밀번호 발송",
            description = "이메일과 이름이 일치하는 활성 회원에게 임시 비밀번호를 이메일로 발송합니다."
    )
    @PostMapping("/reset")
    public ApiResponse<Void> reset(@Valid @RequestBody PasswordResetRequest request) {
        passwordResetService.reset(request.email(), request.name());
        return new ApiResponse<>(HttpStatus.OK,
                "회원 정보가 일치하면 임시 비밀번호를 이메일로 발송합니다.", null);
    }
}
