package com.roomit.roomit.branch.controller.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record BranchHolidayCreateRequest(
        @NotNull LocalDate date,
        @Size(max = 255) String reason
) {}
