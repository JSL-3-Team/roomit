package com.roomit.roomit.space.controller.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SpaceCreateRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull @Min(1) Integer capacity,
        @NotNull @Min(1) Long priceHour
) {}