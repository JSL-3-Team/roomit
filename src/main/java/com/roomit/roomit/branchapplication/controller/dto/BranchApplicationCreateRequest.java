package com.roomit.roomit.branchapplication.controller.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record BranchApplicationCreateRequest(
        // 담당하려는 지점. 정하지 않았으면 비워도 됨
        Long branchId,
        @NotBlank(message = "신청 사유를 입력해주세요.")
        @Size(max = 500, message = "신청 사유는 500자 이내로 입력해주세요.") String reason,
        @NotNull(message = "사업자번호를 입력해주세요.")
        @Pattern(regexp = "[0-9]{10}", message = "사업자번호는 하이픈 없이 숫자 10자리로 입력해주세요.") String businessNumber
) {
}
