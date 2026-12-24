package com.roomit.roomit.branch.controller.dto;

import com.roomit.roomit.branch.domain.BranchHoliday;

import java.time.LocalDate;

public record BranchHolidayInfo(Long id, Long branchId, LocalDate date, String reason) {
    public static BranchHolidayInfo from(BranchHoliday holiday) {
        return new BranchHolidayInfo(holiday.getId(), holiday.getBranch().getId(),
                holiday.getHolidayDate(), holiday.getReason());
    }
}
