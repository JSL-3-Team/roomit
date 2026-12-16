package com.roomit.roomit.member.controller.dto;

import com.roomit.roomit.member.service.MemberTokenService.Tokens;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Duration;

public record MemberTokenResponse(String accessToken, String tokenType, long expiresIn) {
    public static MemberTokenResponse from(Tokens tokens) {
        Jwt accessToken = tokens.accessToken();
        long expiresIn = Duration.between(accessToken.getIssuedAt(), accessToken.getExpiresAt()).toSeconds();
        return new MemberTokenResponse(accessToken.getTokenValue(), "Bearer", expiresIn);
    }

    @Override
    public String toString() {
        return "MemberTokenResponse[redacted]";
    }
}
