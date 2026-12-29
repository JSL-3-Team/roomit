package com.roomit.roomit.branch.controller.dto;

import com.roomit.roomit.branch.domain.Branch;
import com.roomit.roomit.branch.domain.StoreStatus;

import java.math.BigDecimal;
import java.util.List;

public record BranchInfo(
        Long id,
        String name,
        String address,
        String addressDetail,
        String phoneNumber,
        BigDecimal latitude,
        BigDecimal longitude,
        StoreStatus status,
        List<String> images
) {
    public static BranchInfo from(Branch branch, List<String> images) {
        return new BranchInfo(
                branch.getId(),
                branch.getName(),
                branch.getAddress(),
                branch.getAddressDetail(),
                branch.getPhoneNumber(),
                branch.getLatitude(),
                branch.getLongitude(),
                branch.getStatus(),
                images
        );
    }
}
