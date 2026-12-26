package com.oceanmooc.backend.course.dto;

import java.util.List;

public record PageResponse<T>(
        List<T> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
    public static <T> PageResponse<T> of(
            List<T> items,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {
        return new PageResponse<>(items, page, size, totalElements, totalPages);
    }
}
