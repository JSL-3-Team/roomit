package com.roomit.roomit.branchapplication.service.dto;

import com.roomit.roomit.branchapplication.domain.BranchAdminApplication;

// 신청 + 신청한 회원 정보 + 지점 이름 (지점을 정하지 않은 신청이면 branchName은 null)
public record ApplicationWithApplicant(
        BranchAdminApplication application,
        String memberName,
        String memberEmail,
        String memberPhoneNumber,
        String branchName
) {
}
