package com.roomit.roomit.space.service;

import com.roomit.roomit.branch.domain.Branch;
import com.roomit.roomit.branch.domain.BranchOperatingHour;
import com.roomit.roomit.branch.domain.StoreStatus;
import com.roomit.roomit.branch.repository.BranchHolidayRepository;
import com.roomit.roomit.branch.repository.BranchDataAccess;
import com.roomit.roomit.branch.service.BranchActor;
import com.roomit.roomit.branch.repository.BranchOperatingHourDataAccess;
import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.domain.ReservationStatus;
import com.roomit.roomit.reservation.service.ReservationService;
import com.roomit.roomit.space.controller.dto.AvailabilityResponse;
import com.roomit.roomit.space.controller.dto.SpaceCreateRequest;
import com.roomit.roomit.space.controller.dto.SpaceInfo;
import com.roomit.roomit.space.controller.dto.SpaceUpdateRequest;
import com.roomit.roomit.space.domain.Space;
import com.roomit.roomit.space.domain.SpaceImage;
import com.roomit.roomit.space.exception.SpaceErrorCode;
import com.roomit.roomit.space.repository.SpaceDataAccess;
import com.roomit.roomit.space.repository.SpaceImageRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class SpaceService {

    private static final List<ReservationStatus> BLOCKING_RESERVATION_STATUSES =
            List.of(ReservationStatus.PENDING_PAYMENT, ReservationStatus.CONFIRMED);

    @Autowired
    private SpaceDataAccess spaceDataAccess;

    @Autowired
    private BranchDataAccess branchDataAccess;

    @Autowired
    private BranchOperatingHourDataAccess branchOperatingHourDataAccess;

    @Autowired
    private BranchHolidayRepository branchHolidayRepository;

    @Autowired
    private SpaceImageRepository spaceImageRepository;

    @Autowired
    private ReservationService reservationService;

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Seoul");

    // 예약 가능 기간(오늘 포함 4주). ReservationService의 RESERVED_TIME_WEEKS와 같은 값으로 맞춰야 한다.
    private static final int RESERVABLE_WEEKS = 4;

    public List<SpaceInfo> getSpaces(Long branchId) {
        // 삭제된 지점에는 공간 목록을 보이게 하지 않음.
        branchDataAccess.findById(branchId)
                .filter(branch -> branch.getDeletedAt() == null)
                .orElseThrow(() -> new BusinessException(SpaceErrorCode.BRANCH_NOT_FOUND));
        List<Space> spaces = spaceDataAccess.findAllByBranch_IdAndDeletedAtIsNull(branchId);
        if (spaces.isEmpty()) {
            return List.of();
        }
        // 공간마다 사진을 따로 조회하지 않고, 여러 공간의 사진을 한 번에 조회해 연결한다.
        List<Long> spaceIds = spaces.stream().map(Space::getId).toList();
        Map<Long, List<String>> photos = spaceImageRepository.findBySpaceIdInOrderBySortOrderAscIdAsc(spaceIds)
                .stream().collect(Collectors.groupingBy(SpaceImage::getSpaceId,
                        Collectors.mapping(SpaceImage::url, Collectors.toList())));
        return spaces.stream()
                .map(space -> SpaceInfo.from(space, photos.getOrDefault(space.getId(), List.of())))
                .toList();
    }

    public SpaceInfo getSpace(Long spaceId) {
        return withImages(findActiveSpace(spaceId));
    }

    private SpaceInfo withImages(Space space) {
        List<String> photos = spaceImageRepository.findBySpaceIdOrderBySortOrderAscIdAsc(space.getId())
                .stream().map(SpaceImage::url).toList();
        return SpaceInfo.from(space, photos);
    }

    public AvailabilityResponse getAvailability(Long spaceId, LocalDate date) {
        // 선택한 공간이 속한 지점의 해당 요일 영업시간을 가져옴.
        Space space = findActiveSpace(spaceId);
        short dayOfWeek = (short) date.getDayOfWeek().getValue();
        BranchOperatingHour operatingHour = branchOperatingHourDataAccess
                .findByBranch_IdAndDayOfWeek(space.getBranch().getId(), dayOfWeek)
                .orElse(null);

        boolean holiday = branchHolidayRepository.existsByBranch_IdAndHolidayDate(
                space.getBranch().getId(), date);

        OffsetDateTime dayStart = date.atStartOfDay(BUSINESS_ZONE).toOffsetDateTime();
        OffsetDateTime dayEnd = date.plusDays(1).atStartOfDay(BUSINESS_ZONE).toOffsetDateTime();

        // 결제가 진행 중이거나 확정된 예약은 이미 차 있는 시간으로 가져옴.
        List<Reservation> reservations = spaceDataAccess.findReservationsOverlapping(
                spaceId, dayStart, dayEnd, BLOCKING_RESERVATION_STATUSES);

        // 지점이 운영 중(OPEN)이 아니면 운영 중단(CLOSED)이나 폐업(TERMINATED)이므로 모든 날짜를 영업하지 않는 날로 표시.
        boolean branchNotOpen = space.getBranch().getStatus() != StoreStatus.OPEN;
        // 예약 가능 기간(오늘부터 4주)이 아닌 날짜는 예약할 수 없으므로 영업하지 않는 날로 표시. 오늘은 조회할 때마다 한국 시간으로 계산.
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        boolean outOfPeriod = date.isBefore(today) || !date.isBefore(today.plusWeeks(RESERVABLE_WEEKS));
        // 임시 휴무일이거나, 영업시간이 등록되지 않았거나, 매주 쉬는 요일이어도 영업하지 않는 날로 표시.
        boolean closed = outOfPeriod || branchNotOpen || holiday || operatingHour == null || operatingHour.isClosed();
        LocalTime openTime = closed ? null : operatingHour.getOpenTime();
        LocalTime closeTime = closed ? null : operatingHour.getCloseTime();
        // 화면에 보여줄 예약 시작·종료 시각과 결제 만료 시각을 응답에 담음.
        // 만료 시각은 결제 대기 예약에만 담음. 확정된 예약에도 담으면 화면이 만료된 예약으로 보고 빈 시간으로 표시함.
        List<AvailabilityResponse.OccupiedTime> occupied = reservations.stream()
                .map(reservation -> new AvailabilityResponse.OccupiedTime(
                        reservation.getStartAt(), reservation.getEndAt(),
                        reservation.getStatus() == ReservationStatus.PENDING_PAYMENT
                                ? reservation.getExpiresAt() : null))
                .toList();

        return new AvailabilityResponse(closed, openTime, closeTime, occupied);
    }

    @Transactional
    public SpaceInfo createSpace(Long branchId, SpaceCreateRequest request) {
        // 지점이 존재하고 삭제되지 않은 경우에만 공간을 등록.
        Branch branch = branchDataAccess.findById(branchId)
                .filter(found -> found.getDeletedAt() == null)
                .orElseThrow(() -> new BusinessException(SpaceErrorCode.BRANCH_NOT_FOUND));
        return saveSpace(branch, request);
    }

    @Transactional
    public SpaceInfo createSpaceForBranchAdmin(Long branchId, BranchActor actor, SpaceCreateRequest request) {
        // ADMIN이거나 지점의 담당 관리자인지 먼저 확인한다.
        Branch branch = findManageableBranch(branchId, actor);
        return saveSpace(branch, request);
    }

    private SpaceInfo saveSpace(Branch branch, SpaceCreateRequest request) {
        Space space = Space.create(branch, request.name(), request.capacity(), request.priceHour());
        try {
            return SpaceInfo.from(spaceDataAccess.saveAndFlush(space), List.of());
        } catch (DataIntegrityViolationException exception) {
            throw translateSpaceConstraint(exception);
        }
    }

    @Transactional
    public SpaceInfo updateSpace(Long spaceId, SpaceUpdateRequest request) {
        Space space = findActiveSpace(spaceId);
        return updateSpace(space, request);
    }

    @Transactional
    public SpaceInfo updateSpaceForBranchAdmin(Long branchId, Long spaceId, BranchActor actor,
                                               SpaceUpdateRequest request) {
        // 요청 지점을 관리할 수 있는지 확인하고, 공간도 해당 지점에 속하는지 확인한다.
        findManageableBranch(branchId, actor);
        Space space = findActiveSpace(spaceId);
        if (!space.getBranch().getId().equals(branchId)) {
            throw new BusinessException(SpaceErrorCode.SPACE_NOT_FOUND);
        }
        return updateSpace(space, request);
    }

    private SpaceInfo updateSpace(Space space, SpaceUpdateRequest request) {
        space.update(request.name(), request.capacity(), request.priceHour(), request.status());
        try {
            return withImages(spaceDataAccess.saveAndFlush(space));
        } catch (DataIntegrityViolationException exception) {
            throw translateSpaceConstraint(exception);
        }
    }

    @Transactional
    public void deleteSpace(Long spaceId) {
        deleteWithoutReservation(lockActiveSpace(spaceId));
    }

    @Transactional
    public void deleteSpaceForBranchAdmin(Long branchId, Long spaceId, BranchActor actor) {
        // 다른 지점의 ID를 URL에 넣어 공간을 삭제하지 못하도록 두 관계를 모두 검사한다.
        findManageableBranch(branchId, actor);
        Space space = lockActiveSpace(spaceId);
        if (!space.getBranch().getId().equals(branchId)) {
            throw new BusinessException(SpaceErrorCode.SPACE_NOT_FOUND);
        }
        deleteWithoutReservation(space);
    }

    // 남은 예약이 없을 때만 소프트 삭제한다. 확인하는 사이 예약이 생기지 않도록 잠근 공간을 넘겨야 한다.
    private void deleteWithoutReservation(Space lockedSpace) {
        reservationService.ensureNoActiveReservationsInSpace(lockedSpace.getId());
        lockedSpace.delete();
    }

    private Space lockActiveSpace(Long spaceId) {
        return spaceDataAccess.lockActiveSpace(spaceId)
                .orElseThrow(() -> new BusinessException(SpaceErrorCode.SPACE_NOT_FOUND));
    }

    // ADMIN은 모든 지점, BRANCH_ADMIN은 담당 지점의 공간만 관리할 수 있다.
    private Branch findManageableBranch(Long branchId, BranchActor actor) {
        Branch branch = branchDataAccess.findByIdAndDeletedAtIsNull(branchId)
                .orElseThrow(() -> new BusinessException(SpaceErrorCode.BRANCH_NOT_FOUND));
        if (!actor.canManage(branch)) {
            throw new BusinessException(SpaceErrorCode.BRANCH_ADMIN_ACCESS_DENIED);
        }
        return branch;
    }

    private Space findActiveSpace(Long spaceId) {
        return spaceDataAccess.findByIdAndDeletedAtIsNull(spaceId)
                .orElseThrow(() -> new BusinessException(SpaceErrorCode.SPACE_NOT_FOUND));
    }

    private RuntimeException translateSpaceConstraint(DataIntegrityViolationException exception) {
        // 같은 지점에 이름이 중복되지 않게 막기.
        Throwable cause = exception;
        while (cause != null) {
            if (cause instanceof ConstraintViolationException constraintViolation
                    && "uk_space_active_name".equals(constraintViolation.getConstraintName())) {
                return new BusinessException(SpaceErrorCode.SPACE_NAME_DUPLICATED);
            }
            cause = cause.getCause();
        }
        return exception;
    }
}
