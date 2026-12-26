package com.oceanmooc.backend.student.dto;

import java.time.Instant;

public final class NoteResponses {
   private NoteResponses() {
   }

   public static record NoteView(Long id, Long studentId, Long courseId, Long chapterId, Long videoId, String videoTitle, Double timestampSeconds, String text, Instant createdAt, Instant updatedAt, long version, String requestId) {
   }

   public static record PlaybackTarget(Long noteId, Long courseId, Long chapterId, Long videoId, String videoTitle, Double timestampSeconds, String text, boolean available, String reason, StudentCourseResponses.VideoAccess media) {
   }
}
