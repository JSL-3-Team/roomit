package com.roomit.roomit.branch.controller.dto;

import com.roomit.roomit.branch.domain.StoreStatus;
import jakarta.validation.constraints.NotNull;

public record BranchStatusUpdateRequest(@NotNull StoreStatus status) {}
