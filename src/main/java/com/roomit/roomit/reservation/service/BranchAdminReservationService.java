package com.roomit.roomit.reservation.service;

import com.roomit.roomit.branch.domain.Branch;
import com.roomit.roomit.branch.exception.BranchErrorCode;
import com.roomit.roomit.branch.repository.BranchDataAccess;
import com.roomit.roomit.branch.service.BranchActor;
import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.global.pagination.Pagination;
import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.repository.ReservationRepository;
import com.roomit.roomit.space.domain.Space;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BranchAdminReservationService {

    private final ReservationRepository reservationRepository;
    private final BranchDataAccess branchDataAccess;

    // 지점의 예약 목록: ADMIN은 모든 지점, BRANCH_ADMIN은 담당 지점만
    public Page<Reservation> findBranchReservations(Long branchId, BranchActor actor,
                                                    ReservationSortType sortType,
                                                    int page, int size) {
        Branch branch = branchDataAccess.findByIdAndDeletedAtIsNull(branchId)
                .orElseThrow(() -> new BusinessException(BranchErrorCode.BRANCH_NOT_FOUND));
        if (!actor.canManage(branch)) {
            throw new BusinessException(BranchErrorCode.BRANCH_ADMIN_REQUIRED);
        }

        Sort sort = (sortType == ReservationSortType.OLDEST)
                ? Sort.by(Sort.Order.asc("startAt"), Sort.Order.asc("id"))
                : Sort.by(Sort.Order.desc("startAt"), Sort.Order.desc("id"));

        return reservationRepository.findAll(inBranch(branchId), Pagination.pageable(page, size, sort));
    }

    // 그 지점에 속한 방들의 예약
    private Specification<Reservation> inBranch(Long branchId) {
        return (root, query, cb) -> {
            Subquery<Long> spaceIds = query.subquery(Long.class);
            Root<Space> space = spaceIds.from(Space.class);
            spaceIds.select(space.<Long>get("id"))
                    .where(cb.equal(space.get("branch").get("id"), branchId));
            return root.get("spaceId").in(spaceIds);
        };
    }
}