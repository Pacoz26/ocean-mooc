package com.oceanmooc.backend.student.dto;

public final class NoteRequests {

    private NoteRequests() {
    }

    public record Create(
            String requestId,
            Long courseId,
            Long videoId,
            Double timestampSeconds,
            String text
    ) {
    }

    public record Update(
            Double timestampSeconds,
            String text,
            Long version
    ) {
    }
}
