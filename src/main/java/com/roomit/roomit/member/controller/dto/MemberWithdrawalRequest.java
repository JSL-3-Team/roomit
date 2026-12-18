package com.roomit.roomit.member.controller.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MemberWithdrawalRequest(@NotBlank @Size(max = 72) String currentPassword) {

    @Override
    public String toString() {
        return "MemberWithdrawalRequest[redacted]";
    }
}
