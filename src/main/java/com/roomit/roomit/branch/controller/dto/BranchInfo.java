package com.roomit.roomit.branch.controller.dto;

import com.roomit.roomit.branch.domain.Branch;
import com.roomit.roomit.branch.domain.StoreStatus;

import java.math.BigDecimal;

public record BranchInfo(
        Long id,
        String name,
        String address,
        String phoneNumber,
        BigDecimal latitude,
        BigDecimal longitude,
        StoreStatus status
) {
    public static BranchInfo from(Branch branch){
        return new BranchInfo(
                branch.getId(),
                branch.getName(),
                branch.getAddress(),
                branch.getPhoneNumber(),
                branch.getLatitude(),
                branch.getLongitude(),
                branch.getStatus()
        );
    }
}