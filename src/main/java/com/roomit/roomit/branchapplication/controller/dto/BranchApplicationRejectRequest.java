package com.roomit.roomit.branchapplication.controller.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BranchApplicationRejectRequest(
        @NotBlank(message = "거절 사유를 입력해주세요.")
        @Size(max = 500, message = "거절 사유는 500자 이내로 입력해주세요.") String rejectReason
) {
}
