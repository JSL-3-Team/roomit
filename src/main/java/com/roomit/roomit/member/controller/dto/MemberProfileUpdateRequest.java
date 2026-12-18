package com.roomit.roomit.member.controller.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record MemberProfileUpdateRequest(
        @NotBlank @Size(max = 72) String currentPassword,
        @Size(max = 100)
        @Pattern(regexp = "(?sU).*\\S.*", message = "이름은 공백일 수 없습니다.")
        String name,
        @Size(max = 20)
        @Pattern(regexp = "(?sU).*\\S.*", message = "전화번호는 공백일 수 없습니다.")
        String phoneNumber,
        @Schema(description = "변경할 때만 입력합니다. 회원가입과 동일한 비밀번호 규칙이 적용됩니다.",
                accessMode = Schema.AccessMode.WRITE_ONLY)
        String newPassword
) {
    @Override
    public String toString() {
        return "MemberProfileUpdateRequest[redacted]";
    }
}
