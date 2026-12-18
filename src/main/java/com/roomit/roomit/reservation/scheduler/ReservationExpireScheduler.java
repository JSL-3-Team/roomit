package com.roomit.roomit.reservation.scheduler;

import com.roomit.roomit.reservation.service.ReservationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ReservationExpireScheduler {

    private final ReservationService reservationService;

    // 이전 실행이 끝나고 1분 뒤 다시 실행
    @Scheduled(fixedDelay = 60_000)
    public void expireOverdueReservations() {
        int count = reservationService.expireOverdueReservations();
        if (count > 0) {
            log.info("결제 대기 만료 처리: {}건", count);
        }
    }
    // 이전 실행이 끝나고 10분 뒤 다시 실행
    @Scheduled(fixedDelay = 600_000)
    public void completeFinishedReservations() {
        int count = reservationService.completeFinishedReservations();
        if (count > 0) {
            log.info("이용 완료 처리 : {}건", count);
        }
    }
}