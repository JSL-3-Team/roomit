package com.roomit.roomit.reservation.service;

import com.roomit.roomit.branch.domain.Branch;
import com.roomit.roomit.branch.domain.BranchOperatingHour;
import com.roomit.roomit.branch.domain.StoreStatus;
import com.roomit.roomit.branch.repository.BranchOperatingHourDataAccess;
import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.global.pagination.Pagination;
import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.domain.ReservationStatus;
import com.roomit.roomit.reservation.exception.ReservationErrorCode;
import com.roomit.roomit.reservation.repository.ReservationRepository;
import com.roomit.roomit.reservation.repository.ReservationSpecs;
import com.roomit.roomit.reservation.service.dto.ReservationState;
import com.roomit.roomit.reservation.service.dto.ReservedTimeSlot;
import com.roomit.roomit.space.domain.Space;
import com.roomit.roomit.space.domain.SpaceStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReservationService {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    // 오늘을 포함해 4주(28일)까지 예약 가능
    private static final int RESERVED_TIME_WEEKS = 4;
    // 한 사람이 동시에 가질 수 있는 결제 대기 예약 수
    private static final int MAX_PENDING_RESERVATIONS = 3;
    // 자정(24:00)까지 영업하는 날은 닫는 시간을 23:59:59로 등록하기로 함
    private static final LocalTime MIDNIGHT_CLOSE = LocalTime.of(23, 59, 59);

    private final ReservationRepository reservationRepository;
    private final BranchOperatingHourDataAccess branchOperatingHourDataAccess;

    @Transactional
    public Reservation create(Long memberId, Long spaceId,
                              OffsetDateTime startAt, OffsetDateTime endAt,
                              int headcount, String memo) {

        OffsetDateTime now = OffsetDateTime.now();

        if (!startAt.isBefore(endAt)) {
            throw new BusinessException(ReservationErrorCode.INVALID_TIME_RANGE);
        }
        validateHourUnit(startAt, endAt);

        if (startAt.isBefore(now)) {
            throw new BusinessException(ReservationErrorCode.PAST_RESERVATION_TIME);
        }
        validateReservationPeriod(startAt);

        // 공간 조회 + 잠금 (동시성 제어): 없거나 삭제된 공간이면 404
        // 같은 방을 동시에 예약하면 먼저 잠근 요청이 끝날 때까지 나머지는 여기서 기다림
        // → 아래 "겹침 검사 → 저장"을 한 명씩 하게 되어 같은 시간 예약이 2개 생기지 않음
        Space space = reservationRepository.findSpaceForUpdate(spaceId)
                .orElseThrow(() -> new BusinessException(ReservationErrorCode.SPACE_NOT_FOUND));

        // 방이 속한 지점이 삭제됐거나 영업 중(OPEN)이 아니면 거절
        // (화면에서 숨겨도 직접 요청이 올 수 있으므로 서버에서도 막음)
        Branch branch = space.getBranch();
        if (branch.getDeletedAt() != null || branch.getStatus() != StoreStatus.OPEN) {
            throw new BusinessException(ReservationErrorCode.BRANCH_NOT_AVAILABLE);
        }

        // 관리자가 막아 둔 방이면 거절
        if (space.getStatus() != SpaceStatus.AVAILABLE) {
            throw new BusinessException(ReservationErrorCode.SPACE_NOT_AVAILABLE);
        }

        // 정원보다 많은 인원이면 거절
        if (headcount > space.getCapacity()) {
            throw new BusinessException(ReservationErrorCode.HEADCOUNT_EXCEEDED);
        }

        // 지점 영업시간 안에 들어가는지 (휴무일, 영업시간 밖이면 거절)
        validateOperatingHours(space, startAt, endAt);

        // 확정 예약, 아직 만료 전인 결제 대기 예약과 겹치면 거절
        // (잠금을 기다렸다 들어온 요청은 앞 요청이 저장한 예약까지 보고 검사함)
        if (reservationRepository.existsOverlapping(spaceId, startAt, endAt,
                ReservationStatus.CONFIRMED, ReservationStatus.PENDING_PAYMENT, now)) {
            throw new BusinessException(ReservationErrorCode.RESERVATION_TIME_CONFLICT);
        }

        // 결제 대기(만료 전) 예약이 이미 3개면 거절
        if (reservationRepository.countByMemberIdAndStatusAndExpiresAtAfter(
                memberId, ReservationStatus.PENDING_PAYMENT, now) >= MAX_PENDING_RESERVATIONS) {
            throw new BusinessException(ReservationErrorCode.PENDING_LIMIT_EXCEEDED);
        }

        // 가격: 예약 시점의 공간 가격을 예약에 복사해 둠 (나중에 공간 가격이 바뀌어도 이 예약은 그대로)
        long pricePerHour = space.getPriceHour();
        long minutes = Duration.between(startAt, endAt).toMinutes();
        long totalPrice = pricePerHour * minutes / 60;

        return reservationRepository.save(Reservation.createPending(
                memberId, spaceId, startAt, endAt, headcount, memo, pricePerHour, totalPrice));
    }

    // ===== 남은 예약이 있으면 막기 (지점·공간·휴무일 코드에서 호출) =====
    // MANDATORY: 호출하는 쪽의 트랜잭션 안에서만 실행됨
    // → 방 잠금이 폐점·삭제·휴무일 저장이 끝날 때까지 유지됨

    // 지점 폐점, 지점 삭제 전에 호출
    @Transactional(propagation = Propagation.MANDATORY)
    public void ensureNoActiveReservationsInBranch(Long branchId) {
        reservationRepository.findBranchSpacesForUpdate(branchId);
        if (reservationRepository.existsActiveInBranch(branchId,
                ReservationStatus.CONFIRMED, ReservationStatus.PENDING_PAYMENT, OffsetDateTime.now())) {
            throw new BusinessException(ReservationErrorCode.ACTIVE_RESERVATION_EXISTS);
        }
    }

    // 방 삭제 전에 호출
    @Transactional(propagation = Propagation.MANDATORY)
    public void ensureNoActiveReservationsInSpace(Long spaceId) {
        reservationRepository.findSpaceForUpdate(spaceId);
        if (reservationRepository.existsActiveInSpace(spaceId,
                ReservationStatus.CONFIRMED, ReservationStatus.PENDING_PAYMENT, OffsetDateTime.now())) {
            throw new BusinessException(ReservationErrorCode.ACTIVE_RESERVATION_EXISTS);
        }
    }

    // 휴무일 등록 전에 호출
    @Transactional(propagation = Propagation.MANDATORY)
    public void ensureNoActiveReservationsOnDate(Long branchId, LocalDate date) {
        reservationRepository.findBranchSpacesForUpdate(branchId);
        OffsetDateTime from = date.atStartOfDay(KST).toOffsetDateTime();
        OffsetDateTime to = date.plusDays(1).atStartOfDay(KST).toOffsetDateTime();
        if (reservationRepository.existsActiveInBranchBetween(branchId, from, to,
                ReservationStatus.CONFIRMED, ReservationStatus.PENDING_PAYMENT, OffsetDateTime.now())) {
            throw new BusinessException(ReservationErrorCode.ACTIVE_RESERVATION_EXISTS);
        }
    }

    // 만료 시각이 지난 결제 대기 예약을 EXPIRED로 변경 (스케줄러가 1분마다 호출)
    @Transactional
    public int expireOverdueReservations() {
        return reservationRepository.expireOverdue(
                ReservationStatus.PENDING_PAYMENT, ReservationStatus.EXPIRED, OffsetDateTime.now());
    }

    // 이용 시간이 끝난 확정 예약을 COMPLETED로 변경 (스케줄러가 10분마다 호출)
    @Transactional
    public int completeFinishedReservations() {
        return reservationRepository.completeFinished(
                ReservationStatus.CONFIRMED, ReservationStatus.COMPLETED, OffsetDateTime.now());
    }

    // 예약 확정: 결제 완료(DONE) 후 결제 쪽에서 호출
    // 예외를 던지지 않고 결과를 돌려줌 -> 결제 쪽은 isSuccess()가 false면 환불
    @Transactional
    public ReservationConfirmResult confirm(Long reservationId) {
        int updated = reservationRepository.confirmIfPending(reservationId,
                ReservationStatus.PENDING_PAYMENT, ReservationStatus.CONFIRMED, OffsetDateTime.now());
        if (updated == 1) {
            return ReservationConfirmResult.CONFIRMED;
        }

        // 바뀐 게 없으면 DB의 현재 상태를 보고 이유 판단
        return reservationRepository.findStateById(reservationId)
                .map(state -> switch (state.status()) {
                    case CONFIRMED -> ReservationConfirmResult.ALREADY_CONFIRMED;
                    // 결제 대기인데 안 바뀜 = 시간이 지났는데 스케줄러가 아직 안 돈 경우
                    case EXPIRED, PENDING_PAYMENT -> ReservationConfirmResult.EXPIRED;
                    default -> ReservationConfirmResult.INVALID_STATUS;
                })
                .orElse(ReservationConfirmResult.NOT_FOUND);
    }

    // 내 예약 취소 (사용자): 본인의 결제 대기 예약만, 이용 시작 전까지
    @Transactional
    public void cancelMyReservation(Long reservationId, Long memberId) {
        findMyReservation(reservationId, memberId);   // 없거나 남의 예약이면 404
        cancelPendingOrThrow(reservationId);
    }

    // 관리자 취소: 아무 회원의 결제 대기 예약, 이용 시작 전까지
    @Transactional
    public void cancelByAdmin(Long reservationId) {
        findById(reservationId);                       // 없으면 404
        cancelPendingOrThrow(reservationId);
    }

    // 확정 예약 취소: 결제 쪽에서 환불을 끝낸 뒤 호출
    // 예외를 던지지 않고 결과를 돌려줌 (환불 전 기한 확인은 결제 쪽에서)
    @Transactional
    public ReservationCancelResult cancel(Long reservationId) {
        int updated = reservationRepository.cancelConfirmed(reservationId,
                ReservationStatus.CONFIRMED, ReservationStatus.CANCELED, OffsetDateTime.now());
        if (updated == 1) {
            return ReservationCancelResult.CANCELED;
        }

        // 바뀐 게 없으면 DB의 현재 상태를 보고 이유 판단
        return reservationRepository.findStateById(reservationId)
                .map(state -> state.status() == ReservationStatus.CANCELED
                        ? ReservationCancelResult.ALREADY_CANCELED
                        : ReservationCancelResult.INVALID_STATUS)
                .orElse(ReservationCancelResult.NOT_FOUND);
    }

    // 공간의 예약된 시간 목록: 오늘 00:00(한국 시간)부터 4주 동안, 시간을 막고 있는 예약만
    // (다른 도메인에서 예약 가능 시간을 계산할 때 사용)
    public List<ReservedTimeSlot> findReservedTimeSlots(Long spaceId) {
        OffsetDateTime now = OffsetDateTime.now(KST);
        OffsetDateTime from = LocalDate.now(KST).atStartOfDay(KST).toOffsetDateTime();
        OffsetDateTime to = from.plusWeeks(RESERVED_TIME_WEEKS);

        return reservationRepository.findReservedTimeSlots(spaceId, from, to,
                ReservationStatus.CONFIRMED, ReservationStatus.PENDING_PAYMENT, now);
    }

    // 예약 번호로 조회 (본인 확인 없음: 관리자 상세, 결제 연동 등 내부용)
    public Reservation findById(Long id) {
        return reservationRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ReservationErrorCode.RESERVATION_NOT_FOUND));
    }

    // 내 예약 상세: 남의 예약이면 없는 것처럼 404
    public Reservation findMyReservation(Long id, Long memberId) {
        Reservation reservation = findById(id);
        if (!reservation.getMemberId().equals(memberId)) {
            throw new BusinessException(ReservationErrorCode.RESERVATION_NOT_FOUND);
        }
        return reservation;
    }

    // 내 예약 목록: 로그인한 회원의 예약만
    public Page<Reservation> findMyReservations(Long memberId, ReservationSortType sortType,
                                                int page, int size) {
        return reservationRepository.findAll(
                ReservationSpecs.memberIdEq(memberId), pageable(sortType, page, size));
    }

    // 관리자 목록: 전체 예약, 회원 번호로 검색 (안 넣으면 전체)
    public Page<Reservation> searchReservations(Long memberId, ReservationSortType sortType,
                                                int page, int size) {
        return reservationRepository.findAll(
                ReservationSpecs.memberIdEq(memberId), pageable(sortType, page, size));
    }

    // 결제 대기 예약 취소 공통 처리 (사용자, 관리자)
    // 취소가 안 되면 이유를 찾아서 예외
    private void cancelPendingOrThrow(Long reservationId) {
        OffsetDateTime now = OffsetDateTime.now();
        int updated = reservationRepository.cancelPending(reservationId,
                ReservationStatus.PENDING_PAYMENT, ReservationStatus.CANCELED, now);
        if (updated == 1) {
            return;
        }

        // 바뀐 게 없으면 DB의 현재 상태를 보고 이유 판단
        ReservationState state = reservationRepository.findStateById(reservationId)
                .orElseThrow(() -> new BusinessException(ReservationErrorCode.RESERVATION_NOT_FOUND));
        ReservationErrorCode errorCode = switch (state.status()) {
            case CANCELED -> ReservationErrorCode.RESERVATION_ALREADY_CANCELED;
            case CONFIRMED -> ReservationErrorCode.RESERVATION_REFUND_REQUIRED;
            case EXPIRED -> ReservationErrorCode.RESERVATION_EXPIRED;
            // 결제 대기인데 안 바뀜 = 결제 시간이 지났거나, 이용 시작 시간이 지남
            case PENDING_PAYMENT -> !state.expiresAt().isAfter(now)
                    ? ReservationErrorCode.RESERVATION_EXPIRED
                    : ReservationErrorCode.CANCEL_PERIOD_PASSED;
            default -> ReservationErrorCode.INVALID_RESERVATION_STATUS;
        };
        throw new BusinessException(errorCode);
    }

    // 정렬만 정하고, 페이지 번호·크기 보정은 공통 Pagination에 맡김
    private Pageable pageable(ReservationSortType sortType, int page, int size) {
        Sort sort = (sortType == ReservationSortType.OLDEST)
                ? Sort.by(Sort.Order.asc("startAt"), Sort.Order.asc("id"))
                : Sort.by(Sort.Order.desc("startAt"), Sort.Order.desc("id"));

        return Pagination.pageable(page, size, sort);
    }

    // 4주 제한: 오늘(한국 시간)부터 28일 안에 시작하는 예약만 가능
    private void validateReservationPeriod(OffsetDateTime startAt) {
        OffsetDateTime limit = LocalDate.now(KST)
                .plusWeeks(RESERVED_TIME_WEEKS)
                .atStartOfDay(KST)
                .toOffsetDateTime();
        if (!startAt.isBefore(limit)) {
            throw new BusinessException(ReservationErrorCode.RESERVATION_PERIOD_EXCEEDED);
        }
    }

    // 영업시간 확인: 예약이 그 요일 영업시간 안에 들어가는지
    // - 영업시간은 하루 안에서만 존재 (DB 규칙: 닫는 시간 > 여는 시간)
    // - 자정까지 영업하는 날은 닫는 시간이 23:59:59
    // - 예약 끝이 다음 날 00:00 정각이면 그날 24:00으로 봄
    private void validateOperatingHours(Space space, OffsetDateTime startAt, OffsetDateTime endAt) {
        LocalDateTime start = startAt.atZoneSameInstant(KST).toLocalDateTime();
        LocalDateTime end = endAt.atZoneSameInstant(KST).toLocalDateTime();

        // 임시/지정 휴무일이면 거절 (요일별 영업시간보다 우선)
        if (reservationRepository.isBranchHoliday(space.getBranch().getId(), start.toLocalDate())) {
            throw new BusinessException(ReservationErrorCode.BRANCH_CLOSED_DAY);
        }

        // 시작 날짜의 요일 영업시간 (월요일 1 ~ 일요일 7)
        short dayOfWeek = (short) start.getDayOfWeek().getValue();
        BranchOperatingHour operatingHour = branchOperatingHourDataAccess
                .findByBranch_IdAndDayOfWeek(space.getBranch().getId(), dayOfWeek)
                .orElse(null);

        // 영업시간이 등록 안 됐거나 휴무일
        if (operatingHour == null || operatingHour.isClosed()) {
            throw new BusinessException(ReservationErrorCode.BRANCH_CLOSED_DAY);
        }

        // 여는 시간보다 일찍 시작
        if (start.toLocalTime().isBefore(operatingHour.getOpenTime())) {
            throw new BusinessException(ReservationErrorCode.OUTSIDE_OPERATING_HOURS);
        }

        // 다음 날 00:00 정각에 끝나는 예약 = 그날 24:00까지 -> 자정까지 영업하는 날만 가능
        boolean endsAtMidnight = end.toLocalDate().equals(start.toLocalDate().plusDays(1))
                && end.toLocalTime().equals(LocalTime.MIDNIGHT);
        if (endsAtMidnight) {
            if (operatingHour.getCloseTime().isBefore(MIDNIGHT_CLOSE)) {
                throw new BusinessException(ReservationErrorCode.OUTSIDE_OPERATING_HOURS);
            }
            return;
        }

        // 그 외에는 같은 날 안에서 닫는 시간까지 끝나야 함 (자정 넘김 불가)
        if (!end.toLocalDate().equals(start.toLocalDate())
                || end.toLocalTime().isAfter(operatingHour.getCloseTime())) {
            throw new BusinessException(ReservationErrorCode.OUTSIDE_OPERATING_HOURS);
        }
    }

    private void validateHourUnit(OffsetDateTime startAt, OffsetDateTime endAt) {
        if (!isOnTheHour(startAt) || !isOnTheHour(endAt)) {
            throw new BusinessException(ReservationErrorCode.INVALID_TIME_UNIT);
        }
    }

    private boolean isOnTheHour(OffsetDateTime time) {
        return time.getMinute() == 0 && time.getSecond() == 0 && time.getNano() == 0;
    }
}