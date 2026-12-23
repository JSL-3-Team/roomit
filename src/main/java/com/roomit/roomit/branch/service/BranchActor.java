package com.roomit.roomit.branch.service;

import com.roomit.roomit.branch.domain.Branch;
import com.roomit.roomit.branch.exception.BranchErrorCode;
import com.roomit.roomit.global.exception.BusinessException;
import org.springframework.security.oauth2.jwt.Jwt;

// 지점을 관리하려는 로그인 회원. ADMIN은 모든 지점을, BRANCH_ADMIN은 담당 지점만 관리할 수 있다.
public record BranchActor(Long memberId, boolean admin) {

    // 로그인 토큰에서 역할과 회원 ID를 꺼낸다. ADMIN, BRANCH_ADMIN이 아니면 거부한다.
    public static BranchActor from(Jwt jwt) {
        String role = jwt == null ? null : jwt.getClaimAsString("role");
        boolean admin = "ADMIN".equals(role);
        if (!admin && !"BRANCH_ADMIN".equals(role)) {
            throw new BusinessException(BranchErrorCode.BRANCH_ADMIN_REQUIRED);
        }
        try {
            // JWT subject는 로그인 회원 ID다. 요청 본문의 회원 ID는 권한 판단에 쓰지 않는다.
            return new BranchActor(Long.parseLong(jwt.getSubject()), admin);
        } catch (NumberFormatException exception) {
            throw new BusinessException(BranchErrorCode.BRANCH_ADMIN_REQUIRED);
        }
    }

    // ADMIN이면 모든 지점, BRANCH_ADMIN이면 본인이 담당하는 지점만 true
    public boolean canManage(Branch branch) {
        return admin || branch.isManagedBy(memberId);
    }
}
