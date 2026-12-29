package com.roomit.roomit.branchapplication.domain;

import com.roomit.roomit.branchapplication.exception.BranchApplicationErrorCode;
import com.roomit.roomit.global.exception.BusinessException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

// 일반 회원이 지점 관리자(BRANCH_ADMIN)가 되려고 낸 신청
@Entity
@Table(name = "branch_admin_application")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BranchAdminApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "application_id")
    private Long id;

    // 신청한 회원
    @Column(name = "member_id", nullable = false, updatable = false)
    private Long memberId;

    // 담당하려는 지점. 지점을 정하지 않고 신청하면 null
    @Column(name = "branch_id", updatable = false)
    private Long branchId;

    @Column(nullable = false, length = 500, updatable = false)
    private String reason;

    // 하이픈 없는 숫자 10자리
    @Column(name = "business_number", nullable = false, length = 10, updatable = false)
    private String businessNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ApplicationStatus status;

    // 거절했을 때만 값이 있음
    @Column(name = "reject_reason", length = 500)
    private String rejectReason;

    // 승인하거나 거절한 관리자와 그 시각. 심사 중이면 null
    @Column(name = "processed_by")
    private Long processedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "processed_at")
    private OffsetDateTime processedAt;

    // 새 신청은 항상 심사 중(PENDING)으로 시작한다.
    public static BranchAdminApplication create(Long memberId, Long branchId, String reason, String businessNumber) {
        BranchAdminApplication application = new BranchAdminApplication();
        application.memberId = memberId;
        application.branchId = branchId;
        application.reason = reason;
        application.businessNumber = businessNumber;
        application.status = ApplicationStatus.PENDING;
        application.createdAt = OffsetDateTime.now();
        return application;
    }

    public void approve(Long adminId) {
        process(ApplicationStatus.APPROVED, adminId);
    }

    public void reject(Long adminId, String rejectReason) {
        process(ApplicationStatus.REJECTED, adminId);
        this.rejectReason = rejectReason;
    }

    // 심사 중인 신청만 처리할 수 있다. 처리한 관리자와 시각도 함께 기록한다.
    private void process(ApplicationStatus status, Long adminId) {
        if (this.status != ApplicationStatus.PENDING) {
            throw new BusinessException(BranchApplicationErrorCode.APPLICATION_ALREADY_PROCESSED);
        }
        this.status = status;
        this.processedBy = adminId;
        this.processedAt = OffsetDateTime.now();
    }
}
