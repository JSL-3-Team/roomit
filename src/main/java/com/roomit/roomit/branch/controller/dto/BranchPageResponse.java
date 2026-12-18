package com.roomit.roomit.branch.controller.dto;

import org.springframework.data.domain.Page;
import java.util.List;

// Spring Page 구현 세부사항 대신 목록과 페이지 요약 정보만 API에 노출한다.
public record BranchPageResponse<T>(List<T> content, int page, int size,
                                    long totalElements, int totalPages,
                                    boolean hasNext) {
    public static <T> BranchPageResponse<T> from(Page<T> result) {
        return new BranchPageResponse<>(result.getContent(), result.getNumber(),
                result.getSize(), result.getTotalElements(), result.getTotalPages(), result.hasNext());
    }
}
