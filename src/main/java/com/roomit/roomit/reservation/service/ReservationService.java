package com.roomit.roomit.reservation.service;

import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.domain.ReservationStatus;
import com.roomit.roomit.reservation.exception.ReservationErrorCode;
import com.roomit.roomit.reservation.repository.ReservationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReservationService {

    private static final List<ReservationStatus> BLOCKING_STATUSES =
            List.of(ReservationStatus.PENDING_PAYMENT, ReservationStatus.CONFIRMED);

    private final ReservationRepository reservationRepository;
    // TODO: Space 코드가 올라오면 SpaceRepository 주입

    @Transactional
    public Reservation create(Long memberId, Long spaceId,
                              OffsetDateTime startAt, OffsetDateTime endAt,
                              int headcount, String memo) {

        if (!startAt.isBefore(endAt)) {
            throw new BusinessException(ReservationErrorCode.INVALID_TIME_RANGE);
        }
        validateHourUnit(startAt, endAt);

        // TODO: Space 락 조회 (findByIdForUpdate)
        // TODO: space.isAvailable() 검사 -> SPACE_NOT_AVAILABLE
        // TODO: space.canAccommodate(headcount) 검사 -> HEADCOUNT_EXCEEDED

        if (reservationRepository.existsOverlapping(spaceId, startAt, endAt, BLOCKING_STATUSES)) {
            throw new BusinessException(ReservationErrorCode.RESERVATION_TIME_CONFLICT);
        }

        // TODO: Space에서 가격을 읽도록 교체 (지금은 임시값)
        long pricePerHour = 10000L;
        long minutes = Duration.between(startAt, endAt).toMinutes();
        long totalPrice = pricePerHour * minutes / 60;

        return reservationRepository.save(Reservation.createPending(
                memberId, spaceId, startAt, endAt, headcount, memo, pricePerHour, totalPrice));
    }

    public Reservation findById(Long id) {
        return reservationRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ReservationErrorCode.RESERVATION_NOT_FOUND));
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