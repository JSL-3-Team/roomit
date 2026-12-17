package com.roomit.roomit.reservation.service;

public enum ReservationSortType {
    LATEST,   // 최신순 (이용 시작 시각이 늦은 예약이 먼저)
    OLDEST    // 오래된순 (이용 시작 시각이 이른 예약이 먼저)
}