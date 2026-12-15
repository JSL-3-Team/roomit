package com.roomit.roomit.member.controller.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MemberLoginRequest(
        @NotBlank @Email @Size(max = 100) String email,
        @NotBlank @Size(max = 72) String password
) {
    @Override
    public String toString() {
        return "MemberLoginRequest[redacted]";
    }
}
