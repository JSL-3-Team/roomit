package com.roomit.roomit.member.controller.dto;

public record EmailSendResponse(long expiresInSeconds, long resendAfterSeconds) {
}
