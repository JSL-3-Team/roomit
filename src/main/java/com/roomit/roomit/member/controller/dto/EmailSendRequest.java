package com.roomit.roomit.member.controller.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EmailSendRequest(@NotBlank @Email @Size(max = 100) String email) {
}
