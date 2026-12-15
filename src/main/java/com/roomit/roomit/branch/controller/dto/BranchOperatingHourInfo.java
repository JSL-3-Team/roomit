package com.roomit.roomit.branch.controller.dto;

import com.roomit.roomit.branch.domain.BranchOperatingHour;

import java.time.LocalTime;

public record BranchOperatingHourInfo(
        Long id,
        Long branchId,
        short dayOfWeek,
        LocalTime openTime,
        LocalTime closeTime,
        boolean closed
) {
    public static BranchOperatingHourInfo from(BranchOperatingHour operatingHour) {
        return new BranchOperatingHourInfo(operatingHour.getId(), operatingHour.getBranch().getId(),
                operatingHour.getDayOfWeek(), operatingHour.getOpenTime(), operatingHour.getCloseTime(),
                operatingHour.isClosed());
    }
}