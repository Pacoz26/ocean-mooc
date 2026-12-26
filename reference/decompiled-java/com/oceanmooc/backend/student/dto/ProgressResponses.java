package com.oceanmooc.backend.student.dto;

import java.time.Instant;
import java.util.List;

public final class ProgressResponses {
   private ProgressResponses() {
   }

   public static record SessionView(Long sessionId, Long courseId, Long videoId, String status, Instant createdAt, Instant lastActivityAt, Instant expiresAt) {
   }

   public static record EventReceipt(Long eventId, Long sessionId, Long courseId, Long videoId, int sequence, double fromSeconds, double toSeconds, double positionSeconds, double activeSeconds, double playbackRate, Instant receivedAt, boolean replayed) {
   }

   public static record VideoProgressView(Long videoId, Long chapterId, String title, int durationSeconds, double coveredSeconds, double progressPercent, boolean completed, double lastPositionSeconds, double activeSeconds, Instant updatedAt) {
   }

   public static record CourseProgressView(Long courseId, String courseName, int videoCount, int totalDurationSeconds, double coveredSeconds, double progressPercent, boolean completed, double activeSeconds, double completionThresholdPercent, List<VideoProgressView> videos) {
   }
}
