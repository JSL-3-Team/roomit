package com.roomit.roomit.branch.controller.dto;

import jakarta.validation.constraints.*;

public record BranchCreateRequest(

        @NotBlank
        @Size(max = 100)
        String name,

        @NotBlank
        @Size(max = 300)
        String address,

        @Size(max = 20)
        String phoneNumber,

        @Size(max = 500)
        String reservationUrl
) {}
