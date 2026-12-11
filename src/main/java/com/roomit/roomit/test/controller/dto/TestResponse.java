package com.roomit.roomit.test.controller.dto;

import com.roomit.roomit.test.domain.TestEntity;

import java.time.OffsetDateTime;

public record TestResponse(Long id, String name, OffsetDateTime createdAt) {

    public static TestResponse from(TestEntity entity) {
        return new TestResponse(entity.getId(), entity.getName(), entity.getCreatedAt());
    }
}
