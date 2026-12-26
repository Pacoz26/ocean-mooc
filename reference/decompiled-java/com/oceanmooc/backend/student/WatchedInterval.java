package com.oceanmooc.backend.student;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Generated;

@Entity
@Table(
   name = "watched_interval",
   indexes = {@Index(
   name = "idx_watched_interval_progress",
   columnList = "video_progress_id, start_seconds"
)}
)
public class WatchedInterval {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "video_progress_id",
      nullable = false
   )
   private Long videoProgressId;
   @Column(
      name = "start_seconds",
      nullable = false
   )
   private double startSeconds;
   @Column(
      name = "end_seconds",
      nullable = false
   )
   private double endSeconds;

   @Generated
   public static WatchedIntervalBuilder builder() {
      return new WatchedIntervalBuilder();
   }

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public Long getVideoProgressId() {
      return this.videoProgressId;
   }

   @Generated
   public double getStartSeconds() {
      return this.startSeconds;
   }

   @Generated
   public double getEndSeconds() {
      return this.endSeconds;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setVideoProgressId(final Long videoProgressId) {
      this.videoProgressId = videoProgressId;
   }

   @Generated
   public void setStartSeconds(final double startSeconds) {
      this.startSeconds = startSeconds;
   }

   @Generated
   public void setEndSeconds(final double endSeconds) {
      this.endSeconds = endSeconds;
   }

   @Generated
   public WatchedInterval() {
   }

   @Generated
   public WatchedInterval(final Long id, final Long videoProgressId, final double startSeconds, final double endSeconds) {
      this.id = id;
      this.videoProgressId = videoProgressId;
      this.startSeconds = startSeconds;
      this.endSeconds = endSeconds;
   }

   @Generated
   public static class WatchedIntervalBuilder {
      @Generated
      private Long id;
      @Generated
      private Long videoProgressId;
      @Generated
      private double startSeconds;
      @Generated
      private double endSeconds;

      @Generated
      WatchedIntervalBuilder() {
      }

      @Generated
      public WatchedIntervalBuilder id(final Long id) {
         this.id = id;
         return this;
      }

      @Generated
      public WatchedIntervalBuilder videoProgressId(final Long videoProgressId) {
         this.videoProgressId = videoProgressId;
         return this;
      }

      @Generated
      public WatchedIntervalBuilder startSeconds(final double startSeconds) {
         this.startSeconds = startSeconds;
         return this;
      }

      @Generated
      public WatchedIntervalBuilder endSeconds(final double endSeconds) {
         this.endSeconds = endSeconds;
         return this;
      }

      @Generated
      public WatchedInterval build() {
         return new WatchedInterval(this.id, this.videoProgressId, this.startSeconds, this.endSeconds);
      }

      @Generated
      public String toString() {
         return "WatchedInterval.WatchedIntervalBuilder(id=" + this.id + ", videoProgressId=" + this.videoProgressId + ", startSeconds=" + this.startSeconds + ", endSeconds=" + this.endSeconds + ")";
      }
   }
}
