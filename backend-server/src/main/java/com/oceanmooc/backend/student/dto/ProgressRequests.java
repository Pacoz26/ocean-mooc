package com.oceanmooc.backend.student.dto;

public final class ProgressRequests {

    private ProgressRequests() {
    }

    public record SessionCreate(
            Long courseId,
            Long videoId
    ) {
    }

    public record EventCreate(
            Long sessionId,
            Integer sequence,
            Double fromSeconds,
            Double toSeconds,
            Double positionSeconds,
            Double activeSeconds,
            Double playbackRate
    ) {
    }
}
