package com.roomit.roomit.branch.controller.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BranchUpdateRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 300) String address,
        // 층, 호수 같은 상세주소 (선택). 비워서 보내면 기존 상세주소가 삭제됨
        @Size(max = 100) String addressDetail,
        @Size(max = 20) String phoneNumber
) {}
