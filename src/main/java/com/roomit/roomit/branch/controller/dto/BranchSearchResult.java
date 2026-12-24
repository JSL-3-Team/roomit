package com.roomit.roomit.branch.controller.dto;

import com.roomit.roomit.branch.domain.StoreStatus;
import java.math.BigDecimal;

// 검색 목록용 응답이며, 기준 좌표가 없으면 distanceKm은 null이다.
public record BranchSearchResult(
        Long id, String name, String address, String phoneNumber,
        BigDecimal latitude, BigDecimal longitude, StoreStatus status,
        Double distanceKm, boolean reservationAvailable
) {}
