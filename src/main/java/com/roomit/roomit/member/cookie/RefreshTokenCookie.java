package com.roomit.roomit.member.cookie;

import org.springframework.http.ResponseCookie;

import java.time.Duration;

public final class RefreshTokenCookie {

    public static final String NAME = "__Secure-roomit-refresh";

    private RefreshTokenCookie() {
    }

    public static String create(String value, Duration maxAge) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path("/api/member/refresh")
                .maxAge(maxAge)
                .build().toString();
    }

    public static String expired() {
        return create("", Duration.ZERO);
    }
}
