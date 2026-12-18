package com.roomit.roomit.global.pagination;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public final class Pagination {

    public static final String DEFAULT_PAGE = "0";
    public static final String DEFAULT_SIZE = "5";
    private static final int MAX_SIZE = 50;

    private Pagination() {
    }

    public static Pageable pageable(int page, int size, Sort sort) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
        return PageRequest.of(safePage, safeSize, sort);
    }
}
