package com.roomit.roomit.member.controller;

import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.global.exception.GlobalErrorCode;
import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.member.controller.dto.MemberLoginRequest;
import com.roomit.roomit.member.controller.dto.MemberLoginResponse;
import com.roomit.roomit.member.controller.dto.MemberResponse;
import com.roomit.roomit.member.controller.dto.MemberSignupRequest;
import com.roomit.roomit.member.controller.dto.MemberTokenResponse;
import com.roomit.roomit.member.domain.Member;
import com.roomit.roomit.member.service.MemberService;
import com.roomit.roomit.member.service.MemberTokenService;
import com.roomit.roomit.member.service.MemberTokenService.Tokens;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "멤버", description = "회원가입 및 로그인 관련 API")
@RestController
@RequestMapping("/api/member")
@RequiredArgsConstructor
public class MemberController {
    private static final String REFRESH_COOKIE_NAME = "__Secure-roomit-refresh";

    private final MemberService memberService;
    private final MemberTokenService memberTokenService;

    @Operation(
            summary = "회원가입",
            description = "회원 가입 시 이메일 인증이 선행 되어야 하며 인증 결과의 토큰을 활용, 비밀번호는 8자 이상, 특수문자를 포함 해야함"
    )
    @PostMapping("/signup")
    public ResponseEntity<ApiResponse<MemberResponse>> signup(@Valid @RequestBody MemberSignupRequest request) {
        MemberResponse data = MemberResponse.from(memberService.signup(
                request.email(), request.name(), request.password(), request.phoneNumber(), request.verificationToken()));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(HttpStatus.CREATED, "회원가입에 성공했습니다.", data));
    }

    @Operation(summary = "로그인", description = "회원 정보와 액세스 토큰을 반환하고 리프레시 쿠키를 설정합니다.")
    @PostMapping(value = "/login", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<MemberLoginResponse>> login(@Valid @RequestBody MemberLoginRequest request) {
        Member member = memberService.login(request.email(), request.password());
        Tokens tokens = memberTokenService.issue(member);
        MemberLoginResponse data = MemberLoginResponse.from(member, tokens);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie(tokens))
                .body(new ApiResponse<>(HttpStatus.OK, "로그인에 성공했습니다.", data));
    }

    @Operation(summary = "토큰 갱신", description = "리프레시 쿠키를 확인해 새 액세스 토큰을 발급하고 쿠키를 교체합니다.")
    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<MemberTokenResponse>> refresh(
            @Parameter(required = true, example = "XMLHttpRequest")
            @RequestHeader(name = "X-Requested-With", required = false) String requestedWith,
            @Parameter(hidden = true) @CookieValue(name = REFRESH_COOKIE_NAME, required = false) String refreshToken) {
        if (!"XMLHttpRequest".equals(requestedWith)) {
            throw new BusinessException(GlobalErrorCode.FORBIDDEN);
        }

        Tokens tokens = memberTokenService.refresh(refreshToken);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie(tokens))
                .body(new ApiResponse<>(HttpStatus.OK, "토큰을 갱신했습니다.", MemberTokenResponse.from(tokens)));
    }

    @Operation(summary = "내 회원 정보 조회", security = @SecurityRequirement(name = "bearerAuth"))
    @GetMapping("/me")
    public ResponseEntity<ApiResponse<MemberResponse>> me(@AuthenticationPrincipal Jwt jwt) {
        MemberResponse data = MemberResponse.from(memberService.getActiveMember(Long.parseLong(jwt.getSubject())));
        return ResponseEntity.ok(new ApiResponse<>(HttpStatus.OK, "회원 정보를 조회했습니다.", data));
    }

    private static String refreshCookie(Tokens tokens) {
        return ResponseCookie.from(REFRESH_COOKIE_NAME, tokens.refreshToken())
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path("/api/member/refresh")
                .maxAge(tokens.refreshLifetime())
                .build().toString();
    }
}
