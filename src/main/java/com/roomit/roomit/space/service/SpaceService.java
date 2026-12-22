package com.roomit.roomit.space.service;

import com.roomit.roomit.branch.domain.Branch;
import com.roomit.roomit.branch.domain.BranchOperatingHour;
import com.roomit.roomit.branch.repository.BranchHolidayRepository;
import com.roomit.roomit.branch.repository.BranchDataAccess;
import com.roomit.roomit.branch.repository.BranchOperatingHourDataAccess;
import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.domain.ReservationStatus;
import com.roomit.roomit.space.controller.dto.AvailabilityResponse;
import com.roomit.roomit.space.controller.dto.SpaceCreateRequest;
import com.roomit.roomit.space.controller.dto.SpaceInfo;
import com.roomit.roomit.space.controller.dto.SpaceUpdateRequest;
import com.roomit.roomit.space.domain.Space;
import com.roomit.roomit.space.exception.SpaceErrorCode;
import com.roomit.roomit.space.repository.SpaceDataAccess;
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

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Seoul");

    public List<SpaceInfo> getSpaces(Long branchId) {
        // 삭제된 지점에는 공간 목록을 보이게 하지 않음.
        branchDataAccess.findById(branchId)
                .filter(branch -> branch.getDeletedAt() == null)
                .orElseThrow(() -> new BusinessException(SpaceErrorCode.BRANCH_NOT_FOUND));
        return spaceDataAccess.findAllByBranch_IdAndDeletedAtIsNull(branchId)
                .stream().map(SpaceInfo::from).toList();
    }

    public SpaceInfo getSpace(Long spaceId) {
        return SpaceInfo.from(findActiveSpace(spaceId));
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

        // 영업시간이 등록되지 않았거나 휴무일이면 영업하지 않는 날로 표시.
        boolean closed = holiday || operatingHour == null || operatingHour.isClosed();
        LocalTime openTime = closed ? null : operatingHour.getOpenTime();
        LocalTime closeTime = closed ? null : operatingHour.getCloseTime();
        // 화면에 보여줄 예약 시작·종료 시각과 결제 만료 시각을 응답에 담음.
        List<AvailabilityResponse.OccupiedTime> occupied = reservations.stream()
                .map(reservation -> new AvailabilityResponse.OccupiedTime(
                        reservation.getStartAt(), reservation.getEndAt(), reservation.getExpiresAt()))
                .toList();

        return new AvailabilityResponse(closed, openTime, closeTime, occupied);
    }

    @Transactional
    public SpaceInfo createSpace(Long branchId, SpaceCreateRequest request) {
        // 지점이 존재하고 삭제되지 않은 경우에만 공간을 등록.
        Branch branch = branchDataAccess.findById(branchId)
                .filter(found -> found.getDeletedAt() == null)
                .orElseThrow(() -> new BusinessException(SpaceErrorCode.BRANCH_NOT_FOUND));
        Space space = Space.create(branch, request.name(), request.capacity(), request.priceHour());
        try {
            return SpaceInfo.from(spaceDataAccess.saveAndFlush(space));
        } catch (DataIntegrityViolationException exception) {
            throw translateSpaceConstraint(exception);
        }
    }

    @Transactional
    public SpaceInfo updateSpace(Long spaceId, SpaceUpdateRequest request) {
        Space space = findActiveSpace(spaceId);
        space.update(request.name(), request.capacity(), request.priceHour(), request.status());
        try {
            return SpaceInfo.from(spaceDataAccess.saveAndFlush(space));
        } catch (DataIntegrityViolationException exception) {
            throw translateSpaceConstraint(exception);
        }
    }

    @Transactional
    public void deleteSpace(Long spaceId) {
        findActiveSpace(spaceId).delete();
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
