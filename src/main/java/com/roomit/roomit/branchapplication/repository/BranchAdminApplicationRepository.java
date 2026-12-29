package com.roomit.roomit.branchapplication.repository;

import com.roomit.roomit.branchapplication.domain.ApplicationStatus;
import com.roomit.roomit.branchapplication.domain.BranchAdminApplication;
import com.roomit.roomit.branchapplication.service.dto.ApplicationWithApplicant;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BranchAdminApplicationRepository extends JpaRepository<BranchAdminApplication, Long> {

    boolean existsByMemberIdAndStatus(Long memberId, ApplicationStatus status);

    // 회원의 신청 내역 (최신순)
    List<BranchAdminApplication> findAllByMemberIdOrderByCreatedAtDescIdDesc(Long memberId);

    // 관리자용 신청 목록 (최신순). status가 null이면 전체
    // 신청마다 회원과 지점을 따로 조회하지 않도록 한 번에 꺼낸다. 지점 없는 신청도 나오도록 left join 사용
    @Query(value = """
            select new com.roomit.roomit.branchapplication.service.dto.ApplicationWithApplicant(
                a, m.name, m.email, m.phoneNumber, b.name)
            from BranchAdminApplication a
            join Member m on m.id = a.memberId
            left join Branch b on b.id = a.branchId
            where :status is null or a.status = :status
            order by a.createdAt desc, a.id desc
            """,
            countQuery = """
            select count(a) from BranchAdminApplication a
            where :status is null or a.status = :status
            """)
    Page<ApplicationWithApplicant> searchWithApplicant(@Param("status") ApplicationStatus status, Pageable pageable);

    // 두 관리자가 같은 신청을 동시에 처리하지 못하도록 신청을 잠그고 조회한다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from BranchAdminApplication a where a.id = :id")
    Optional<BranchAdminApplication> findByIdForUpdate(@Param("id") Long id);
}
