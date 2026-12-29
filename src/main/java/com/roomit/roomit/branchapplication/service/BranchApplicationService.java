package com.roomit.roomit.branchapplication.service;

import com.roomit.roomit.branch.domain.Branch;
import com.roomit.roomit.branch.repository.BranchDataAccess;
import com.roomit.roomit.branch.service.BranchService;
import com.roomit.roomit.branchapplication.domain.ApplicationStatus;
import com.roomit.roomit.branchapplication.domain.BranchAdminApplication;
import com.roomit.roomit.branchapplication.exception.BranchApplicationErrorCode;
import com.roomit.roomit.branchapplication.repository.BranchAdminApplicationRepository;
import com.roomit.roomit.branchapplication.service.dto.ApplicationWithApplicant;
import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.global.pagination.Pagination;
import com.roomit.roomit.member.domain.Member;
import com.roomit.roomit.member.domain.MemberRole;
import com.roomit.roomit.member.domain.MemberState;
import com.roomit.roomit.member.exception.MemberErrorCode;
import com.roomit.roomit.member.repository.MemberRepository;
import com.roomit.roomit.member.service.MemberService;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BranchApplicationService {

    // 심사 중인 신청을 회원당 1건으로 제한하는 DB 인덱스 (V2 migration)
    private static final String PENDING_MEMBER_CONSTRAINT = "uk_branch_admin_application_pending_member";

    private final BranchAdminApplicationRepository applicationRepository;
    private final MemberRepository memberRepository;
    private final BranchDataAccess branchDataAccess;
    private final BranchService branchService;
    private final MemberService memberService;

    // 지점 관리자 신청
    @Transactional
    public BranchAdminApplication apply(Long memberId, Long branchId, String reason, String businessNumber) {
        // 1. 활성 회원인지 확인
        Member member = memberRepository.findById(memberId)
                .filter(found -> found.getState() == MemberState.ACTIVE)
                .orElseThrow(() -> new BusinessException(MemberErrorCode.AUTHENTICATION_REQUIRED));

        // 2. 일반 회원만 신청 가능. 토큰은 예전 권한일 수 있어서 DB의 현재 권한으로 확인
        if (member.getRole() != MemberRole.USER) {
            throw new BusinessException(BranchApplicationErrorCode.USER_ROLE_REQUIRED);
        }

        // 3. 이미 심사 중인 신청이 있으면 거절 (거절된 뒤에는 다시 신청할 수 있음)
        if (applicationRepository.existsByMemberIdAndStatus(memberId, ApplicationStatus.PENDING)) {
            throw new BusinessException(BranchApplicationErrorCode.APPLICATION_ALREADY_PENDING);
        }

        // 4. 지점을 골랐다면 삭제되지 않았고 담당자가 없는 지점인지 확인
        if (branchId != null) {
            Branch branch = branchDataAccess.findByIdAndDeletedAtIsNull(branchId)
                    .orElseThrow(() -> new BusinessException(BranchApplicationErrorCode.BRANCH_NOT_FOUND));
            if (branch.getBranchAdminMemberId() != null) {
                throw new BusinessException(BranchApplicationErrorCode.BRANCH_ALREADY_MANAGED);
            }
        }

        // 5. 저장. 동시에 두 번 눌러서 3번 검사를 둘 다 통과해도 DB 인덱스가 하나만 남긴다.
        try {
            return applicationRepository.saveAndFlush(
                    BranchAdminApplication.create(memberId, branchId, reason.strip(), businessNumber));
        } catch (DataIntegrityViolationException exception) {
            if (isPendingDuplicate(exception)) {
                throw new BusinessException(BranchApplicationErrorCode.APPLICATION_ALREADY_PENDING);
            }
            throw exception;
        }
    }

    // 내 신청 내역 (최신순)
    public List<BranchAdminApplication> findMyApplications(Long memberId) {
        return applicationRepository.findAllByMemberIdOrderByCreatedAtDescIdDesc(memberId);
    }

    // 관리자용 신청 목록 (최신순). status를 비우면 전체. 정렬은 쿼리 안에 있어서 여기서는 정렬 없이 넘김
    public Page<ApplicationWithApplicant> searchApplications(ApplicationStatus status, int page, int size) {
        return applicationRepository.searchWithApplicant(
                status, Pagination.pageable(page, size, Sort.unsorted()));
    }

    // 승인: 신청 상태 변경 + 회원 권한 변경 + 담당 지점 지정
    // 한 트랜잭션이라 하나라도 실패하면 모두 취소된다.
    @Transactional
    public void approve(Long applicationId, Long adminId) {
        // 1. 신청을 승인 상태로 변경 (이미 처리된 신청이면 거절)
        BranchAdminApplication application = findForUpdate(applicationId);
        application.approve(adminId);

        // 2. 신청한 뒤에 탈퇴·정지됐거나 권한이 바뀌었을 수 있으니, 회원을 잠그고 다시 확인
        Member member = memberRepository.findByIdForUpdate(application.getMemberId())
                .filter(found -> found.getState() == MemberState.ACTIVE && found.getRole() == MemberRole.USER)
                .orElseThrow(() -> new BusinessException(BranchApplicationErrorCode.APPLICANT_NOT_ELIGIBLE));

        // 3. 지점을 골라 신청했으면 담당자가 없는지 먼저 확인. 그 사이 다른 담당자가 생겼으면 덮어쓰지 않고 거절
        //    권한을 바꾼 뒤에 거절하면 승인은 취소돼도 회원이 로그아웃될 수 있어서, 권한 변경보다 먼저 확인한다.
        Long branchId = application.getBranchId();
        if (branchId != null) {
            Branch branch = branchDataAccess.lockActiveBranch(branchId)
                    .orElseThrow(() -> new BusinessException(BranchApplicationErrorCode.BRANCH_NOT_FOUND));
            if (branch.getBranchAdminMemberId() != null) {
                throw new BusinessException(BranchApplicationErrorCode.BRANCH_ALREADY_MANAGED);
            }
        }

        // 4. 권한만 BRANCH_ADMIN으로 변경 (이름, 전화번호, 상태는 null을 넘겨 그대로 둠)
        //    회원의 기존 토큰은 updateMember에서 무효가 되므로, 다시 로그인해야 새 권한이 적용된다.
        memberService.updateMember(member.getId(), null, null, MemberRole.BRANCH_ADMIN, null);

        // 5. 신청한 지점의 담당자로 지정
        //    지점 없이 신청한 회원은 승인된 뒤에 지점을 직접 등록하면 담당자가 된다.
        if (branchId != null) {
            branchService.changeBranchAdmin(branchId, member.getId());
        }
    }

    // 거절: 사유를 남기고 상태만 변경. 회원 권한은 그대로이고 다시 신청할 수 있음
    @Transactional
    public void reject(Long applicationId, Long adminId, String rejectReason) {
        findForUpdate(applicationId).reject(adminId, rejectReason.strip());
    }

    private BranchAdminApplication findForUpdate(Long applicationId) {
        return applicationRepository.findByIdForUpdate(applicationId)
                .orElseThrow(() -> new BusinessException(BranchApplicationErrorCode.APPLICATION_NOT_FOUND));
    }

    // 심사 중인 신청이 이미 있어서 생긴 DB 오류인지 확인한다. 다른 DB 오류와 구분하려고 인덱스 이름을 본다.
    private static boolean isPendingDuplicate(DataIntegrityViolationException exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation
                    && PENDING_MEMBER_CONSTRAINT.equals(violation.getConstraintName())) {
                return true;
            }
        }
        return false;
    }
}
