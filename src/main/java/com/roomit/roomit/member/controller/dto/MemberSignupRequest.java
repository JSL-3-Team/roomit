package com.roomit.roomit.member.controller.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record MemberSignupRequest(
        @NotBlank @Email @Size(max = 100) String email,
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(min = 8, max = 72)
        @Pattern(regexp = "(?s).*\\p{Punct}.*", message = "비밀번호에는 특수문자가 최소 1개 포함되어야 합니다.")
        String password,
        @NotBlank @Size(max = 20) String phoneNumber,
        @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{43}") String verificationToken
) {
    @Override
    public String toString() {
        return "MemberSignupRequest[redacted]";
    }
}
