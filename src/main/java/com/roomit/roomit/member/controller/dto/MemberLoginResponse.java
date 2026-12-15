package com.roomit.roomit.member.controller.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.roomit.roomit.member.domain.Member;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Duration;

public record MemberLoginResponse(
        @JsonUnwrapped MemberResponse member,
        String accessToken,
        String tokenType,
        long expiresIn
) {
    public static MemberLoginResponse from(Member member, Jwt token) {
        long expiresIn = Duration.between(token.getIssuedAt(), token.getExpiresAt()).toSeconds();
        return new MemberLoginResponse(MemberResponse.from(member), token.getTokenValue(), "Bearer", expiresIn);
    }

    @Override
    public String toString() {
        return "MemberLoginResponse[redacted]";
    }
}
