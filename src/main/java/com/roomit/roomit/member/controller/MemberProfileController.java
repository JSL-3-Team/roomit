package com.roomit.roomit.member.controller;

import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.member.controller.dto.MemberProfileUpdateRequest;
import com.roomit.roomit.member.controller.dto.MemberResponse;
import com.roomit.roomit.member.cookie.RefreshTokenCookie;
import com.roomit.roomit.member.service.MemberService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "회원", description = "회원가입 및 본인 계정 관리 API")
@RestController
@RequestMapping("/api/user/member/profile")
@RequiredArgsConstructor
public class MemberProfileController {

    private final MemberService memberService;

    @Operation(summary = "내 회원 정보 조회", security = @SecurityRequirement(name = "bearerAuth"))
    @GetMapping
    public ResponseEntity<ApiResponse<MemberResponse>> getProfile(@AuthenticationPrincipal Jwt jwt) {
        MemberResponse data = MemberResponse.from(memberService.getActiveMember(Long.parseLong(jwt.getSubject())));
        return ResponseEntity.ok(new ApiResponse<>(HttpStatus.OK, "회원 정보를 조회했습니다.", data));
    }

    @Operation(summary = "내 회원 정보 수정", description = "이름과 전화번호 중 전달한 값을 수정합니다.",
            security = @SecurityRequirement(name = "bearerAuth"))
    @PatchMapping
    public ResponseEntity<ApiResponse<MemberResponse>> updateProfile(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody MemberProfileUpdateRequest request) {
        MemberResponse data = MemberResponse.from(memberService.updateProfile(
                Long.parseLong(jwt.getSubject()), request.name(), request.phoneNumber()));
        return ResponseEntity.ok(new ApiResponse<>(HttpStatus.OK, "회원 정보를 수정했습니다.", data));
    }

    @Operation(summary = "회원 탈퇴", security = @SecurityRequirement(name = "bearerAuth"),
            responses = @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "회원 탈퇴 완료"))
    @DeleteMapping
    public ResponseEntity<Void> withdraw(@AuthenticationPrincipal Jwt jwt) {
        memberService.withdraw(Long.parseLong(jwt.getSubject()));
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, RefreshTokenCookie.expired())
                .build();
    }
}
