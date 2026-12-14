package com.roomit.roomit.member.controller.dto;

public record EmailVerifyResponse(String verificationToken, long expiresInSeconds) {
    @Override
    public String toString() {
        return "EmailVerifyResponse[redacted]";
    }
}
