package com.roomit.roomit.branch.service;

import com.roomit.roomit.branch.controller.dto.BranchAdminMemberInfo;
import com.roomit.roomit.branch.controller.dto.BranchCreateRequest;
import com.roomit.roomit.branch.controller.dto.BranchInfo;
import com.roomit.roomit.branch.controller.dto.BranchUpdateRequest;
import com.roomit.roomit.branch.client.KakaoLocalClient;
import com.roomit.roomit.branch.domain.Branch;
import com.roomit.roomit.branch.domain.BranchImage;
import com.roomit.roomit.branch.exception.BranchErrorCode;
import com.roomit.roomit.branch.repository.BranchDataAccess;
import com.roomit.roomit.branch.repository.BranchImageRepository;
import com.roomit.roomit.branch.repository.BranchSearchProjection;
import com.roomit.roomit.branch.domain.StoreStatus;
import com.roomit.roomit.branch.controller.dto.BranchSearchResult;
import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.member.domain.MemberRole;
import com.roomit.roomit.member.domain.MemberState;
import com.roomit.roomit.member.repository.MemberRepository;
import com.roomit.roomit.reservation.service.ReservationService;
import com.roomit.roomit.space.domain.Space;
import com.roomit.roomit.space.repository.SpaceDataAccess;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class
BranchService {

    // schema.sql로 만든 DB와 migration을 적용한 DB는 제약 조건 이름이 다르다.
    private static final Set<String> BRANCH_ADMIN_UNIQUE_CONSTRAINTS =
            Set.of("branch_branch_admin_member_id_key", "uk_branch_admin_member_id");

    private final BranchDataAccess branchDataAccess;
    private final KakaoLocalClient kakaoLocalClient;
    private final BranchImageRepository branchImages;
    private final MemberRepository memberRepository;
    private final SpaceDataAccess spaceDataAccess;
    private final ReservationService reservationService;

    public BranchService(BranchDataAccess branchDataAccess, KakaoLocalClient kakaoLocalClient,
                         BranchImageRepository branchImages, MemberRepository memberRepository,
                         SpaceDataAccess spaceDataAccess, ReservationService reservationService) {
        this.branchDataAccess = branchDataAccess;
        this.kakaoLocalClient = kakaoLocalClient;
        this.branchImages = branchImages;
        this.memberRepository = memberRepository;
        this.spaceDataAccess = spaceDataAccess;
        this.reservationService = reservationService;
    }

    public List<BranchInfo> getBranches(){
        // 삭제된 지점과 승인 대기 중인 지점은 일반 목록에서 제외한다.
        return withImages(branchDataAccess.findAllByStatusNotAndDeletedAtIsNullOrderByIdAsc(StoreStatus.PENDING));
    }

    // 로그인한 관리자가 관리할 수 있는 지점 목록을 조회한다.
    // ADMIN은 전체 지점, BRANCH_ADMIN은 본인이 담당하는 지점만 나온다. 담당 지점이 없으면 빈 목록이다.
    // 다시 운영할 수 있도록 운영 중단(CLOSED) 지점도 포함한다.
    // ADMIN은 승인하고 담당자는 결과를 확인할 수 있도록 승인 대기(PENDING) 지점도 포함한다.
    public List<BranchInfo> getManagedBranches(BranchActor actor) {
        if (actor.admin()) {
            return withImages(branchDataAccess.findAllByDeletedAtIsNullOrderByIdAsc());
        }
        return withImages(
                branchDataAccess.findAllByBranchAdminMemberIdAndDeletedAtIsNullOrderByIdAsc(actor.memberId()));
    }

    // 지점마다 사진을 따로 조회하지 않고, 여러 지점의 사진을 한 번에 조회해 연결한다.
    private List<BranchInfo> withImages(List<Branch> branches) {
        if (branches.isEmpty()) {
            return List.of();
        }
        List<Long> branchIds = branches.stream().map(Branch::getId).toList();
        Map<Long, List<String>> photos = branchImages.findByBranchIdInOrderBySortOrderAscIdAsc(branchIds)
                .stream().collect(Collectors.groupingBy(BranchImage::getBranchId,
                        Collectors.mapping(BranchImage::url, Collectors.toList())));
        return branches.stream()
                .map(branch -> BranchInfo.from(branch, photos.getOrDefault(branch.getId(), List.of())))
                .toList();
    }

    public BranchInfo createBranch(BranchActor actor, BranchCreateRequest request) {
        // 등록 요청에는 좌표 대신 주소를 받고, 카카오에서 조회한 좌표를 저장
        KakaoLocalClient.Coordinates coordinates = kakaoLocalClient.findCoordinates(request.address());
        Branch branch = Branch.create(
                request.name(),
                request.address(),
                request.phoneNumber(),
                coordinates.latitude(),
                coordinates.longitude()
        );
        // 상세주소(층, 호수)는 좌표 검색에 쓰지 않고 따로 저장한다. 함께 검색하면 주소를 찾지 못할 수 있다.
        branch.changeAddressDetail(request.addressDetail());
        // 지점 관리자가 등록하면 본인을 담당자로 저장한다. ADMIN은 여러 지점을 등록할 수 있도록 미지정으로 둔다.
        if (!actor.admin()) {
            branch.assignBranchAdmin(actor.memberId());
            // 바로 공개되지 않고, ADMIN이 상태를 OPEN으로 바꿔 승인해야 손님에게 보인다.
            branch.waitForApproval();
        }
        return BranchInfo.from(saveWithBranchAdmin(branch), List.of());
    }

    // 손님용 상세 조회. 승인 대기 중인 지점은 없는 지점처럼 응답한다.
    public BranchInfo getBranch(Long branchId){
        Branch branch = findActiveBranch(branchId);
        if (branch.getStatus() == StoreStatus.PENDING) {
            throw new BusinessException(BranchErrorCode.BRANCH_NOT_FOUND);
        }
        return withImages(branch);
    }

    // 지점의 현재 담당자 회원 ID를 조회한다. 담당자가 없으면 null이다.
    public BranchAdminMemberInfo getBranchAdmin(Long branchId) {
        return new BranchAdminMemberInfo(findActiveBranch(branchId).getBranchAdminMemberId());
    }

    @Transactional
    public BranchInfo updateBranch(Long branchId, BranchUpdateRequest request) {
        Branch branch = findActiveBranch(branchId);
        // 주소를 변경할 때 좌표가 예전 주소에 남지 않도록 Kakao에서 다시 조회한다.
        KakaoLocalClient.Coordinates coordinates = kakaoLocalClient.findCoordinates(request.address());
        branch.update(request.name(), request.address(), request.phoneNumber(),
                coordinates.latitude(), coordinates.longitude());
        branch.changeAddressDetail(request.addressDetail());
        return withImages(branch);
    }

    // ADMIN이 지점 상태를 변경한다. 승인 대기 지점을 OPEN으로 바꾸면 승인이다.
    @Transactional
    public BranchInfo changeStatus(Long branchId, StoreStatus status) {
        Branch branch = findActiveBranch(branchId);
        blockChangeToPending(status);
        blockTerminationWithReservations(branchId, status);
        branch.changeStatus(status);
        return withImages(branch);
    }

    // 지점 관리자가 담당 지점의 전화번호를 직접 수정
    @Transactional
    public BranchInfo changePhoneNumber(Long branchId, BranchActor actor, String phoneNumber) {
        Branch branch = findManageableBranch(branchId, actor);
        branch.changePhoneNumber(phoneNumber);
        return withImages(branch);
    }

    // 지점 관리자가 담당 지점의 운영 상태를 직접 변경
    // 운영 중(OPEN)과 운영 중단(CLOSED)만 바꿀 수 있고, 폐업(TERMINATED) 처리와 해제는 ADMIN만 가능
    @Transactional
    public BranchInfo changeStatus(Long branchId, BranchActor actor, StoreStatus status) {
        Branch branch = findManageableBranch(branchId, actor);
        // 지점 관리자가 스스로 승인하지 못하게 막는다.
        if (branch.getStatus() == StoreStatus.PENDING && !actor.admin()) {
            throw new BusinessException(BranchErrorCode.BRANCH_APPROVAL_PENDING);
        }
        blockChangeToPending(status);
        boolean termination = status == StoreStatus.TERMINATED || branch.getStatus() == StoreStatus.TERMINATED;
        if (termination && !actor.admin()) {
            throw new BusinessException(BranchErrorCode.TERMINATION_ADMIN_ONLY);
        }
        blockTerminationWithReservations(branchId, status);
        branch.changeStatus(status);
        return withImages(branch);
    }

    // 승인 대기는 등록할 때만 정해지고, 상태 변경으로는 되돌릴 수 없다.
    private void blockChangeToPending(StoreStatus status) {
        if (status == StoreStatus.PENDING) {
            throw new BusinessException(BranchErrorCode.CANNOT_CHANGE_TO_PENDING);
        }
    }

    // 폐업(TERMINATED)은 남은 예약이 있으면 막는다.
    // 운영 중단(CLOSED)은 새 예약만 멈추고 기존 예약은 그대로 이용하는 상태라 막지 않는다.
    private void blockTerminationWithReservations(Long branchId, StoreStatus status) {
        if (status == StoreStatus.TERMINATED) {
            reservationService.ensureNoActiveReservationsInBranch(branchId);
        }
    }

    // ADMIN이 지점 담당자를 지정한다. memberId가 null이면 지정을 해제한다.
    // 활성 상태의 BRANCH_ADMIN 회원만 담당자가 될 수 있다.
    @Transactional
    public void changeBranchAdmin(Long branchId, Long memberId) {
        Branch branch = findActiveBranch(branchId);
        if (memberId != null) {
            memberRepository.findById(memberId)
                    .filter(member -> member.getState() == MemberState.ACTIVE
                            && member.getRole() == MemberRole.BRANCH_ADMIN)
                    .orElseThrow(() -> new BusinessException(BranchErrorCode.INVALID_BRANCH_ADMIN_MEMBER));
        }
        branch.assignBranchAdmin(memberId);
        saveWithBranchAdmin(branch);
    }

    // 지점을 소프트 삭제하면서 그 지점의 공간도 함께 소프트 삭제한다.
    // 공간이 남아 있으면 삭제된 지점의 공간이 계속 조회되고 예약될 수 있다.
    @Transactional
    public void deleteBranch(Long branchId) {
        Branch branch = findActiveBranch(branchId);
        // 확인하는 사이 새 예약이 생기지 않도록 공간을 먼저 잠근 뒤, 남은 예약이 있으면 삭제를 막는다.
        List<Space> spaces = spaceDataAccess.lockActiveSpacesInBranch(branchId);
        reservationService.ensureNoActiveReservationsInBranch(branchId);
        // 이미 삭제된 공간은 제외해 기존 삭제 시각을 유지한다.
        spaces.forEach(Space::delete);
        branch.delete();
    }

    public Page<BranchSearchResult> search(String keyword, Double latitude, Double longitude,
                                           Double radiusKm, boolean reservableOnly,
                                           String sort, int page, int size) {
        String normalizedSort = sort == null ? "DEFAULT" : sort.trim().toUpperCase();
        // 거리순이나 반경 검색은 기준 좌표가 필요, 좌표 입력을 먼저 검증한다.
        if (!normalizedSort.equals("DEFAULT") && !normalizedSort.equals("DISTANCE")) {
            throw new BusinessException(BranchErrorCode.INVALID_BRANCH_SEARCH);
        }
        boolean hasLatitude = latitude != null;
        boolean hasLongitude = longitude != null;
        boolean distanceSort = normalizedSort.equals("DISTANCE");
        if (hasLatitude != hasLongitude || (distanceSort && !hasLatitude)
                || (radiusKm != null && (!hasLatitude || radiusKm <= 0))
                || (hasLatitude && (latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180))) {
            throw new BusinessException(BranchErrorCode.INVALID_BRANCH_SEARCH);
        }
        // 조건과 페이지를 DB에 전달해 필터링·거리순 정렬을 메모리 전체 조회 없이 수행한다.
        Page<BranchSearchProjection> result = branchDataAccess.search(
                keyword == null || keyword.isBlank() ? null : keyword.trim(), latitude, longitude,
                radiusKm, reservableOnly, distanceSort, PageRequest.of(page, size));
        return result.map(item -> new BranchSearchResult(item.getId(), item.getName(), item.getAddress(),
                item.getPhoneNumber(), item.getLatitude(), item.getLongitude(), item.getStatus(),
                item.getDistanceKm(), Boolean.TRUE.equals(item.getReservationAvailable())));
    }

    // 한 회원은 한 지점만 담당할 수 있다. DB UNIQUE 위반을 안내 가능한 오류로 바꾼다.
    private Branch saveWithBranchAdmin(Branch branch) {
        try {
            return branchDataAccess.saveAndFlush(branch);
        } catch (DataIntegrityViolationException exception) {
            for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
                if (cause instanceof ConstraintViolationException violation
                        && violation.getConstraintName() != null
                        && BRANCH_ADMIN_UNIQUE_CONSTRAINTS.contains(violation.getConstraintName())) {
                    throw new BusinessException(BranchErrorCode.BRANCH_ADMIN_ALREADY_ASSIGNED);
                }
            }
            throw exception;
        }
    }

    private BranchInfo withImages(Branch branch) {
        List<String> photos = branchImages.findByBranchIdOrderBySortOrderAscIdAsc(branch.getId())
                .stream().map(BranchImage::url).toList();
        return BranchInfo.from(branch, photos);
    }

    // ADMIN은 모든 지점, BRANCH_ADMIN은 담당 지점만 허용
    private Branch findManageableBranch(Long branchId, BranchActor actor) {
        Branch branch = findActiveBranch(branchId);
        if (!actor.canManage(branch)) {
            throw new BusinessException(BranchErrorCode.BRANCH_ADMIN_REQUIRED);
        }
        return branch;
    }

    private Branch findActiveBranch(Long branchId) {
        return branchDataAccess.findByIdAndDeletedAtIsNull(branchId)
                .orElseThrow(() -> new BusinessException(BranchErrorCode.BRANCH_NOT_FOUND));
    }
}
