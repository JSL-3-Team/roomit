package com.roomit.roomit.branch.service;

import com.roomit.roomit.branch.controller.dto.BranchOperatingHourInfo;
import com.roomit.roomit.branch.controller.dto.BranchOperatingHourRequest;
import com.roomit.roomit.branch.domain.Branch;
import com.roomit.roomit.branch.domain.BranchOperatingHour;
import com.roomit.roomit.branch.exception.BranchOperatingHourErrorCode;
import com.roomit.roomit.branch.exception.BranchErrorCode;
import com.roomit.roomit.branch.repository.BranchDataAccess;
import com.roomit.roomit.branch.repository.BranchOperatingHourDataAccess;
import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.space.repository.SpaceDataAccess;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class BranchOperatingHourService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Seoul");
    // 자정(24:00)까지 영업하는 날은 닫는 시간을 23:59:59로 저장한다. (ReservationService와 같은 기준)
    private static final LocalTime MIDNIGHT_CLOSE = LocalTime.of(23, 59, 59);

    @Autowired
    private BranchOperatingHourDataAccess operatingHourDataAccess;

    @Autowired
    private BranchDataAccess branchDataAccess;

    @Autowired
    private SpaceDataAccess spaceDataAccess;

    public List<BranchOperatingHourInfo> getOperatingHours(Long branchId) {
        findActiveBranch(branchId);
        return operatingHourDataAccess.findAllByBranch_IdOrderByDayOfWeek(branchId)
                .stream().map(BranchOperatingHourInfo::from).toList();
    }

    @Transactional
    public BranchOperatingHourInfo saveOperatingHours(Long branchId, BranchActor actor,
                                                       BranchOperatingHourRequest request) {
        Branch branch = findActiveBranch(branchId);
        // ADMIN은 모든 지점, 지점 관리자는 본인에게 배정된 지점의 운영시간만 변경할 수 있다.
        if (!actor.canManage(branch)) {
            throw new BusinessException(BranchErrorCode.BRANCH_ADMIN_REQUIRED);
        }
        validateHours(request);
        short dayOfWeek = request.dayOfWeek().shortValue();
        // 확인하는 사이 새 예약이 생기지 않도록 공간을 먼저 잠근다. 예약 생성도 같은 공간을 잠근다.
        spaceDataAccess.lockActiveSpacesInBranch(branchId);
        Optional<BranchOperatingHour> current = operatingHourDataAccess
                .findByBranch_IdAndDayOfWeek(branchId, dayOfWeek);
        current.ifPresent(hour -> blockIfReservationsFallOutside(branchId, hour, request));

        BranchOperatingHour operatingHour = current
                .orElseGet(() -> BranchOperatingHour.create(branch, dayOfWeek,
                        request.openTime(), request.closeTime(), request.closed()));
        operatingHour.updateHours(request.openTime(), request.closeTime(), request.closed());
        return BranchOperatingHourInfo.from(operatingHourDataAccess.save(operatingHour));
    }

    // 지금 운영시간에는 들어가지만 새 운영시간에는 들어가지 않는 예약이 있으면 변경을 막는다.
    // 이미 운영시간을 벗어나 있던 예약은 이번 변경과 관계없으므로 세지 않는다. (시간을 늘리는 것까지 막히지 않도록)
    private void blockIfReservationsFallOutside(Long branchId, BranchOperatingHour current,
                                                BranchOperatingHourRequest request) {
        boolean fallsOutside = spaceDataAccess
                .findRemainingReservationsInBranch(branchId, OffsetDateTime.now()).stream()
                .filter(reservation -> startOf(reservation).getDayOfWeek().getValue() == request.dayOfWeek())
                .filter(reservation -> fits(reservation,
                        current.isClosed(), current.getOpenTime(), current.getCloseTime()))
                .anyMatch(reservation -> !fits(reservation,
                        request.closed(), request.openTime(), request.closeTime()));
        if (fallsOutside) {
            throw new BusinessException(BranchOperatingHourErrorCode.RESERVATION_OUTSIDE_NEW_HOURS);
        }
    }

    // 예약이 운영시간 안에 들어가는지 확인한다. 쉬는 날이면 들어갈 수 없다.
    private static boolean fits(Reservation reservation, boolean closed, LocalTime openTime, LocalTime closeTime) {
        if (closed) {
            return false;
        }
        LocalDateTime start = startOf(reservation);
        LocalDateTime end = reservation.getEndAt().atZoneSameInstant(BUSINESS_ZONE).toLocalDateTime();
        if (start.toLocalTime().isBefore(openTime)) {
            return false;
        }
        // 다음 날 00:00에 끝나는 예약은 그날 24:00까지로 본다.
        if (!end.toLocalDate().equals(start.toLocalDate())) {
            return !closeTime.isBefore(MIDNIGHT_CLOSE);
        }
        return !end.toLocalTime().isAfter(closeTime);
    }

    // DB 시각은 세계 표준시일 수 있어서, 요일과 시간은 한국 시간으로 바꿔 비교한다.
    private static LocalDateTime startOf(Reservation reservation) {
        return reservation.getStartAt().atZoneSameInstant(BUSINESS_ZONE).toLocalDateTime();
    }

    private Branch findActiveBranch(Long branchId) {
        return branchDataAccess.findById(branchId)
                .filter(branch -> branch.getDeletedAt() == null)
                .orElseThrow(() -> new BusinessException(BranchOperatingHourErrorCode.BRANCH_NOT_FOUND));
    }

    // 휴무일은 시간이 없어야 하고, 영업일은 시작 시간보다 종료 시간이 늦어야 한다.
    private void validateHours(BranchOperatingHourRequest request) {
        boolean valid = request.closed()
                ? request.openTime() == null && request.closeTime() == null
                : request.openTime() != null && request.closeTime() != null
                    && request.closeTime().isAfter(request.openTime());
        if (!valid) {
            throw new BusinessException(BranchOperatingHourErrorCode.INVALID_OPERATING_HOURS);
        }
    }
}
