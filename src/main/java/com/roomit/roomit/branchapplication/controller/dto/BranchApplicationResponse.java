package com.roomit.roomit.branchapplication.controller.dto;

import com.roomit.roomit.branchapplication.domain.ApplicationStatus;
import com.roomit.roomit.branchapplication.domain.BranchAdminApplication;

import java.time.OffsetDateTime;

// 신청한 회원 본인에게 보여주는 신청 내용
public record BranchApplicationResponse(
        Long id,
        Long branchId,          // 지점을 정하지 않은 신청이면 null
        String reason,
        String businessNumber,
        ApplicationStatus status,
        String rejectReason,    // 거절됐을 때만 값이 있음
        OffsetDateTime createdAt,
        OffsetDateTime processedAt
) {
    public static BranchApplicationResponse from(BranchAdminApplication application) {
        return new BranchApplicationResponse(
                application.getId(),
                application.getBranchId(),
                application.getReason(),
                application.getBusinessNumber(),
                application.getStatus(),
                application.getRejectReason(),
                application.getCreatedAt(),
                application.getProcessedAt());
    }
}
