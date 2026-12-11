package com.roomit.roomit.test.controller.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TestCreateRequest(
        @NotBlank @Size(max = 100) String name
) {
}
