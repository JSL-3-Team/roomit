package com.roomit.roomit.space.controller.dto;

import com.roomit.roomit.space.domain.Space;
import com.roomit.roomit.space.domain.SpaceStatus;

import java.time.OffsetDateTime;
import java.util.List;

public record SpaceInfo(
        Long id,
        Long branchId,
        String name,
        int capacity,
        long priceHour,
        SpaceStatus status,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        List<String> images
) {
    public static SpaceInfo from(Space space, List<String> images) {
        return new SpaceInfo(space.getId(), space.getBranch().getId(), space.getName(),
                space.getCapacity(), space.getPriceHour(), space.getStatus(),
                space.getCreatedAt(), space.getUpdatedAt(), images);
    }
}