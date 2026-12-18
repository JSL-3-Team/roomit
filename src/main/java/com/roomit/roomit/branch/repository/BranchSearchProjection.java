package com.roomit.roomit.branch.repository;

import com.roomit.roomit.branch.domain.StoreStatus;
import java.math.BigDecimal;

// 지점 검색 결과에서 필요한 정보만 담아서 서비스에 전달
public interface BranchSearchProjection {
    Long getId();
    String getName();
    String getAddress();
    String getPhoneNumber();
    BigDecimal getLatitude();
    BigDecimal getLongitude();
    StoreStatus getStatus();
    Double getDistanceKm();
    Boolean getReservationAvailable();
}
