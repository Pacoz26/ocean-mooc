package com.oceanmooc.backend.course.dto;

import java.util.List;

public record CompletenessResponse(
        boolean complete,
        List<Error> errors
) {
    public record Error(String code, String message) {
    }
}
