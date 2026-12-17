package com.roomit.roomit.member.controller;

import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.global.exception.GlobalErrorCode;
import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.member.controller.dto.MemberLoginRequest;
import com.roomit.roomit.member.controller.dto.MemberLoginResponse;
import com.roomit.roomit.member.controller.dto.MemberTokenResponse;
import com.roomit.roomit.member.domain.Member;
import com.roomit.roomit.member.service.MemberService;
import com.roomit.roomit.member.service.MemberTokenService;
import com.roomit.roomit.member.service.MemberTokenService.Tokens;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@Tag(name = "회원 인증", description = "로그인, 토큰 갱신 및 로그아웃 API")
@RestController
@RequestMapping("/api/member")
@RequiredArgsConstructor
public class MemberAuthController {
    private static final String REFRESH_COOKIE_NAME = "__Secure-roomit-refresh";
    private static final DefaultBearerTokenResolver BEARER_TOKENS = new DefaultBearerTokenResolver();

    private final MemberService memberService;
    private final MemberTokenService memberTokenService;

    @Operation(summary = "로그인", description = "회원 정보와 액세스 토큰을 반환하고 리프레시 쿠키를 설정합니다.")
    @PostMapping(value = "/login", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<MemberLoginResponse>> login(@Valid @RequestBody MemberLoginRequest request) {
        Member member = memberService.login(request.email(), request.password());
        Tokens tokens = memberTokenService.issue(member);
        MemberLoginResponse data = MemberLoginResponse.from(member, tokens);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie(tokens.refreshToken(), tokens.refreshLifetime()))
                .body(new ApiResponse<>(HttpStatus.OK, "로그인에 성공했습니다.", data));
    }

    @Operation(summary = "토큰 갱신", description = "리프레시 쿠키를 확인해 새 액세스 토큰을 발급하고 쿠키를 교체합니다.")
    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<MemberTokenResponse>> refresh(
            @Parameter(required = true, example = "XMLHttpRequest")
            @RequestHeader(name = "X-Requested-With", required = false) String requestedWith,
            @Parameter(hidden = true) @CookieValue(name = REFRESH_COOKIE_NAME, required = false) String refreshToken) {
        requireAjaxRequest(requestedWith);
        Tokens tokens = memberTokenService.refresh(refreshToken);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie(tokens.refreshToken(), tokens.refreshLifetime()))
                .body(new ApiResponse<>(HttpStatus.OK, "토큰을 갱신했습니다.", MemberTokenResponse.from(tokens)));
    }

    @Operation(summary = "로그아웃",
            description = "리프레시 세션과 쿠키를 삭제합니다. 유효한 액세스 토큰을 보내면 해당 토큰도 차단합니다.",
            security = @SecurityRequirement(name = "bearerAuth"))
    @DeleteMapping("/refresh")
    public ResponseEntity<Void> logout(
            @Parameter(required = true, example = "XMLHttpRequest")
            @RequestHeader(name = "X-Requested-With", required = false) String requestedWith,
            @Parameter(hidden = true) @CookieValue(name = REFRESH_COOKIE_NAME, required = false) String refreshToken,
            HttpServletRequest request) {
        requireAjaxRequest(requestedWith);
        memberTokenService.logout(refreshToken, logoutAccessToken(request));
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshCookie("", Duration.ZERO))
                .build();
    }

    private static void requireAjaxRequest(String requestedWith) {
        if (!"XMLHttpRequest".equals(requestedWith)) {
            throw new BusinessException(GlobalErrorCode.FORBIDDEN);
        }
    }

    private static String logoutAccessToken(HttpServletRequest request) {
        try {
            return BEARER_TOKENS.resolve(request);
        } catch (OAuth2AuthenticationException ignored) {
            return null;
        }
    }

    private static String refreshCookie(String value, Duration maxAge) {
        return ResponseCookie.from(REFRESH_COOKIE_NAME, value)
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path("/api/member/refresh")
                .maxAge(maxAge)
                .build().toString();
    }
}
