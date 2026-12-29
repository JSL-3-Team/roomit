package com.roomit.roomit.branch.controller.dto;

import jakarta.validation.constraints.*;

public record BranchCreateRequest(

        @NotBlank
        @Size(max = 100)
        String name,

        @NotBlank
        @Size(max = 300)
        String address,

        // 층, 호수 같은 상세주소 (선택)
        @Size(max = 100)
        String addressDetail,

        @Size(max = 20)
        String phoneNumber
) {}
