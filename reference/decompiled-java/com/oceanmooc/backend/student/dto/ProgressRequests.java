package com.oceanmooc.backend.student.dto;

public final class ProgressRequests {
   private ProgressRequests() {
   }

   public static record SessionCreate(Long courseId, Long videoId) {
   }

   public static record EventCreate(Long sessionId, Integer sequence, Double fromSeconds, Double toSeconds, Double positionSeconds, Double activeSeconds, Double playbackRate) {
   }
}
