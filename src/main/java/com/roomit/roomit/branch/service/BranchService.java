package com.roomit.roomit.branch.service;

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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class
BranchService {

    private final BranchDataAccess branchDataAccess;
    private final KakaoLocalClient kakaoLocalClient;
    private final BranchImageRepository branchImages;

    public BranchService(BranchDataAccess branchDataAccess, KakaoLocalClient kakaoLocalClient,
                         BranchImageRepository branchImages) {
        this.branchDataAccess = branchDataAccess;
        this.kakaoLocalClient = kakaoLocalClient;
        this.branchImages = branchImages;
    }

    public List<BranchInfo> getBranches(){
        // 삭제된 지점은 일반 목록에서 제외한다.
        List<Branch> branches = branchDataAccess.findAllByDeletedAtIsNullOrderByIdAsc();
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

    public BranchInfo createBranch(Long branchAdminMemberId, BranchCreateRequest request) {
        // 등록 요청에는 좌표 대신 주소를 받고, 카카오에서 조회한 좌표를 저장
        KakaoLocalClient.Coordinates coordinates = kakaoLocalClient.findCoordinates(request.address());
        Branch branch = Branch.create(
                request.name(),
                request.address(),
                request.phoneNumber(),
                coordinates.latitude(),
                coordinates.longitude()
        );
        // 지점 등록자 본인을 담당자로 저장해 이후 사진·운영 관리 권한의 기준으로 사용한다.
        branch.assignBranchAdmin(branchAdminMemberId);
        return BranchInfo.from(branchDataAccess.save(branch), List.of());
    }

    public BranchInfo getBranch(Long branchId){
        return withImages(findActiveBranch(branchId));
    }

    @Transactional
    public BranchInfo updateBranch(Long branchId, BranchUpdateRequest request) {
        Branch branch = findActiveBranch(branchId);
        // 주소를 변경할 때 좌표가 예전 주소에 남지 않도록 Kakao에서 다시 조회한다.
        KakaoLocalClient.Coordinates coordinates = kakaoLocalClient.findCoordinates(request.address());
        branch.update(request.name(), request.address(), request.phoneNumber(),
                coordinates.latitude(), coordinates.longitude());
        return withImages(branch);
    }

    @Transactional
    public BranchInfo changeStatus(Long branchId, StoreStatus status) {
        Branch branch = findActiveBranch(branchId);
        branch.changeStatus(status);
        return withImages(branch);
    }

    @Transactional
    public void deleteBranch(Long branchId) {
        findActiveBranch(branchId).delete();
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

    private BranchInfo withImages(Branch branch) {
        List<String> photos = branchImages.findByBranchIdOrderBySortOrderAscIdAsc(branch.getId())
                .stream().map(BranchImage::url).toList();
        return BranchInfo.from(branch, photos);
    }

    private Branch findActiveBranch(Long branchId) {
        return branchDataAccess.findByIdAndDeletedAtIsNull(branchId)
                .orElseThrow(() -> new BusinessException(BranchErrorCode.BRANCH_NOT_FOUND));
    }
}
