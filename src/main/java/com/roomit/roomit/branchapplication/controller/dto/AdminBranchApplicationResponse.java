package com.roomit.roomit.branchapplication.controller.dto;

import com.roomit.roomit.branchapplication.domain.ApplicationStatus;
import com.roomit.roomit.branchapplication.domain.BranchAdminApplication;
import com.roomit.roomit.branchapplication.service.dto.ApplicationWithApplicant;

import java.time.OffsetDateTime;

// 전체 관리자가 심사할 때 보는 신청 내용
public record AdminBranchApplicationResponse(
        Long id,
        Long memberId,
        String memberName,
        String memberEmail,
        String memberPhoneNumber,
        Long branchId,          // 지점을 정하지 않은 신청이면 branchId, branchName 모두 null
        String branchName,
        String reason,
        String businessNumber,
        ApplicationStatus status,
        String rejectReason,
        Long processedBy,       // 승인하거나 거절한 관리자의 회원 ID
        OffsetDateTime createdAt,
        OffsetDateTime processedAt
) {
    public static AdminBranchApplicationResponse from(ApplicationWithApplicant row) {
        BranchAdminApplication application = row.application();
        return new AdminBranchApplicationResponse(
                application.getId(),
                application.getMemberId(),
                row.memberName(),
                row.memberEmail(),
                row.memberPhoneNumber(),
                application.getBranchId(),
                row.branchName(),
                application.getReason(),
                application.getBusinessNumber(),
                application.getStatus(),
                application.getRejectReason(),
                application.getProcessedBy(),
                application.getCreatedAt(),
                application.getProcessedAt());
    }
}
