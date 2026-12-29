package com.roomit.roomit.branch.controller.dto;

import jakarta.validation.constraints.Size;

// null이거나 빈 값이면 전화번호를 삭제
public record BranchPhoneNumberUpdateRequest(@Size(max = 20) String phoneNumber) {}
