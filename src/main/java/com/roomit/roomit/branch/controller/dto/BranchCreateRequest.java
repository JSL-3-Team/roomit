package com.roomit.roomit.branch.controller.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record BranchCreateRequest(

        @NotBlank
        @Size(max = 100)
        String name,

        @NotBlank
        @Size(max = 300)
        String address,

        @Size(max = 20)
        String phoneNumber,

        @NotNull
        @DecimalMin("-90.0")
        @DecimalMax("90.0")
        BigDecimal latitude,

        @NotNull
        @DecimalMin("-180.0")
        @DecimalMax("180.0")
        BigDecimal longitude,

        @Size(max = 300)
        String googlePlaceId,

        @Size(max = 500)
        String reservationUrl
) {}
