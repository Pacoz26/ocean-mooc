package com.oceanmooc.backend.student;

import com.oceanmooc.backend.common.BusinessException;
import com.oceanmooc.backend.common.ErrorCode;
import com.oceanmooc.backend.course.Chapter;
import com.oceanmooc.backend.course.ChapterRepository;
import com.oceanmooc.backend.course.Course;
import com.oceanmooc.backend.course.CourseRepository;
import com.oceanmooc.backend.course.CourseStatus;
import com.oceanmooc.backend.course.ResourceStatus;
import com.oceanmooc.backend.course.Video;
import com.oceanmooc.backend.course.VideoRepository;
import com.oceanmooc.backend.student.dto.ProgressRequests;
import com.oceanmooc.backend.student.dto.ProgressResponses;
import com.oceanmooc.backend.user.User;
import com.oceanmooc.backend.user.UserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StudentLearningService {
   static final Duration SESSION_TTL = Duration.ofMinutes(10L);
   static final double COMPLETION_THRESHOLD_PERCENT = (double)90.0F;
   private static final double WALL_CLOCK_TOLERANCE_SECONDS = (double)2.0F;
   private static final double RATE_TOLERANCE_SECONDS = (double)1.0F;
   private final Clock clock;
   private final UserRepository userRepository;
   private final CourseRepository courseRepository;
   private final ChapterRepository chapterRepository;
   private final VideoRepository videoRepository;
   private final EnrollmentRepository enrollmentRepository;
   private final LearningSessionRepository sessionRepository;
   private final ProgressEventRepository eventRepository;
   private final VideoProgressRepository progressRepository;
   private final WatchedIntervalRepository intervalRepository;

   @Transactional
   public ProgressResponses.SessionView createSession(String username, ProgressRequests.SessionCreate request) {
      User student = this.currentUser(username);
      if (request == null) {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "request body is required");
      } else if (request.courseId() != null && request.courseId() > 0L) {
         if (request.videoId() != null && request.videoId() > 0L) {
            this.userRepository.findByIdForUpdate(student.getId()).orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "User not found"));
            Course course = (Course)this.courseRepository.findById(request.courseId()).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
            if (course.getStatus() != CourseStatus.PUBLISHED) {
               throw new BusinessException(ErrorCode.COURSE_STATE_CONFLICT, "Only published courses can accept learning sessions");
            } else {
               this.requireEnrollment(student.getId(), course.getId());
               Video video = this.requireVideoInCourse(course.getId(), request.videoId());
               if (video.getResourceStatus() != ResourceStatus.VALID) {
                  throw new BusinessException(ErrorCode.COURSE_STATE_CONFLICT, "Video is not available for learning");
               } else {
                  Instant now = this.now();
                  List<LearningSession> active = this.sessionRepository.findByStudentIdAndStatus(student.getId(), LearningSessionStatus.ACTIVE);

                  for(LearningSession existing : active) {
                     existing.setStatus(this.isExpired(existing, now) ? LearningSessionStatus.EXPIRED : LearningSessionStatus.INVALIDATED);
                     existing.setInvalidatedAt(now);
                     existing.setActiveStudentId((Long)null);
                  }

                  if (!active.isEmpty()) {
                     this.sessionRepository.saveAllAndFlush(active);
                  }

                  LearningSession session = LearningSession.builder().studentId(student.getId()).courseId(course.getId()).videoId(video.getId()).status(LearningSessionStatus.ACTIVE).activeStudentId(student.getId()).activeSecondsTotal((double)0.0F).maxSequence(0).createdAt(now).lastActivityAt(now).build();
                  return this.toSessionView((LearningSession)this.sessionRepository.saveAndFlush(session));
               }
            }
         } else {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "videoId: must be positive");
         }
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "courseId: must be positive");
      }
   }

   @Transactional
   public ProgressResponses.EventReceipt submitEvent(String username, ProgressRequests.EventCreate request) {
      User student = this.currentUser(username);
      if (request == null) {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "request body is required");
      } else if (request.sessionId() != null && request.sessionId() > 0L) {
         if (request.sequence() != null && request.sequence() > 0) {
            this.validateFiniteFields(request);
            String digest = this.eventDigest(request);
            LearningSession session = (LearningSession)this.sessionRepository.findByIdAndStudentIdForUpdate(request.sessionId(), student.getId()).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Learning session not found"));
            ProgressEvent existing = (ProgressEvent)this.eventRepository.findBySessionIdAndSequence(session.getId(), request.sequence()).orElse((Object)null);
            if (existing != null) {
               if (!existing.getPayloadDigest().equals(digest)) {
                  throw new BusinessException(ErrorCode.REQUEST_CONFLICT, "sequence already used with a different payload");
               } else {
                  return this.toReceipt(existing, true);
               }
            } else {
               Instant now = this.now();
               if (session.getStatus() == LearningSessionStatus.ACTIVE && !this.isExpired(session, now)) {
                  if (request.sequence() <= session.getMaxSequence()) {
                     throw new BusinessException(ErrorCode.SEQUENCE_CONFLICT, "Out-of-order unseen sequence rejected");
                  } else {
                     Course course = (Course)this.courseRepository.findById(session.getCourseId()).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
                     if (course.getStatus() != CourseStatus.PUBLISHED) {
                        throw new BusinessException(ErrorCode.COURSE_STATE_CONFLICT, "Only published courses accept progress events");
                     } else {
                        this.requireEnrollment(student.getId(), course.getId());
                        Video video = (Video)this.videoRepository.findById(session.getVideoId()).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Video not found"));
                        if (video.getResourceStatus() != ResourceStatus.VALID) {
                           throw new BusinessException(ErrorCode.COURSE_STATE_CONFLICT, "Video is not available for learning");
                        } else {
                           this.validateEventBounds(request, video.getDurationSeconds());
                           double elapsed = (double)Duration.between(session.getCreatedAt(), now).toMillis() / (double)1000.0F;
                           if (session.getActiveSecondsTotal() + request.activeSeconds() > elapsed + (double)2.0F + 1.0E-6) {
                              throw new BusinessException(ErrorCode.VALIDATION_ERROR, "activeSeconds exceeds session wall-clock duration");
                           } else {
                              VideoProgress progress = (VideoProgress)this.progressRepository.findForUpdate(student.getId(), video.getId()).orElseGet(() -> (VideoProgress)this.progressRepository.saveAndFlush(VideoProgress.builder().studentId(student.getId()).courseId(course.getId()).videoId(video.getId()).lastPositionSeconds((double)0.0F).coveredSeconds((double)0.0F).activeSecondsTotal((double)0.0F).updatedAt(now).build()));
                              ProgressEvent event = (ProgressEvent)this.eventRepository.saveAndFlush(ProgressEvent.builder().sessionId(session.getId()).studentId(student.getId()).courseId(course.getId()).videoId(video.getId()).sequence(request.sequence()).fromSeconds(request.fromSeconds()).toSeconds(request.toSeconds()).positionSeconds(request.positionSeconds()).activeSeconds(request.activeSeconds()).playbackRate(request.playbackRate()).payloadDigest(digest).receivedAt(now).build());
                              progress.setLastPositionSeconds(request.positionSeconds());
                              progress.setActiveSecondsTotal(progress.getActiveSecondsTotal() + request.activeSeconds());
                              if (request.activeSeconds() > (double)0.0F && request.toSeconds() > request.fromSeconds()) {
                                 List<WatchedInterval> existingIntervals = this.intervalRepository.findByVideoProgressIdOrderByStartSecondsAscIdAsc(progress.getId());
                                 List<double[]> merged = mergeIntervals(existingIntervals, request.fromSeconds(), request.toSeconds());
                                 this.intervalRepository.deleteAllByProgressId(progress.getId());
                                 this.intervalRepository.flush();
                                 List<WatchedInterval> replacement = new ArrayList();
                                 double covered = (double)0.0F;

                                 for(double[] interval : merged) {
                                    covered += interval[1] - interval[0];
                                    replacement.add(WatchedInterval.builder().videoProgressId(progress.getId()).startSeconds(interval[0]).endSeconds(interval[1]).build());
                                 }

                                 this.intervalRepository.saveAllAndFlush(replacement);
                                 progress.setCoveredSeconds(Math.min(covered, (double)video.getDurationSeconds()));
                              }

                              progress.setUpdatedAt(now);
                              this.progressRepository.save(progress);
                              session.setMaxSequence(request.sequence());
                              session.setLastActivityAt(now);
                              session.setActiveSecondsTotal(session.getActiveSecondsTotal() + request.activeSeconds());
                              this.sessionRepository.save(session);
                              return this.toReceipt(event, false);
                           }
                        }
                     }
                  }
               } else {
                  throw new BusinessException(ErrorCode.SESSION_INVALID, "Learning session is expired or no longer active");
               }
            }
         } else {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "sequence: must be positive");
         }
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "sessionId: must be positive");
      }
   }

   @Transactional(
      readOnly = true
   )
   public ProgressResponses.EventReceipt getEvent(String username, Long sessionId, int sequence) {
      User student = this.currentUser(username);
      if (sessionId != null && sessionId > 0L) {
         if (sequence <= 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "sequence: must be positive");
         } else {
            LearningSession session = (LearningSession)this.sessionRepository.findByIdAndStudentId(sessionId, student.getId()).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Learning session not found"));
            ProgressEvent event = (ProgressEvent)this.eventRepository.findBySessionIdAndSequence(session.getId(), sequence).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Progress event not found"));
            return this.toReceipt(event, true);
         }
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "sessionId: must be positive");
      }
   }

   @Transactional(
      readOnly = true
   )
   public ProgressResponses.CourseProgressView getCourseProgress(String username, Long courseId) {
      User student = this.currentUser(username);
      if (courseId != null && courseId > 0L) {
         Course course = (Course)this.courseRepository.findById(courseId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
         this.requireEnrollment(student.getId(), course.getId());
         Map<Long, VideoProgress> progressByVideo = new HashMap();

         for(VideoProgress progress : this.progressRepository.findByStudentIdAndCourseId(student.getId(), course.getId())) {
            progressByVideo.put(progress.getVideoId(), progress);
         }

         List<ProgressResponses.VideoProgressView> videos = new ArrayList();
         int totalDuration = 0;
         double totalCovered = (double)0.0F;
         double totalActive = (double)0.0F;

         for(Chapter chapter : this.chapterRepository.findByCourseIdOrderBySortOrderAscIdAsc(course.getId())) {
            for(Video video : this.videoRepository.findByChapterIdOrderBySortOrderAscIdAsc(chapter.getId())) {
               VideoProgress progress = (VideoProgress)progressByVideo.get(video.getId());
               int duration = video.getDurationSeconds();
               totalDuration += duration;
               double covered = progress == null ? (double)0.0F : clamp(progress.getCoveredSeconds(), (double)0.0F, (double)duration);
               double active = progress == null ? (double)0.0F : Math.max((double)0.0F, progress.getActiveSecondsTotal());
               totalCovered += covered;
               totalActive += active;
               double percent = duration <= 0 ? (double)0.0F : clamp(covered * (double)100.0F / (double)duration, (double)0.0F, (double)100.0F);
               videos.add(new ProgressResponses.VideoProgressView(video.getId(), chapter.getId(), video.getTitle(), duration, round3(covered), round2(percent), this.isCompleted(covered, (double)duration), progress == null ? (double)0.0F : round3(progress.getLastPositionSeconds()), round3(active), progress == null ? null : progress.getUpdatedAt()));
            }
         }

         double coursePercent = totalDuration <= 0 ? (double)0.0F : clamp(totalCovered * (double)100.0F / (double)totalDuration, (double)0.0F, (double)100.0F);
         return new ProgressResponses.CourseProgressView(course.getId(), course.getCourseName(), videos.size(), totalDuration, round3(totalCovered), round2(coursePercent), this.isCompleted(totalCovered, (double)totalDuration), round3(totalActive), (double)90.0F, videos);
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "courseId: must be positive");
      }
   }

   static List<double[]> mergeIntervals(List<WatchedInterval> existing, double newStart, double newEnd) {
      List<double[]> intervals = new ArrayList();

      for(WatchedInterval interval : existing) {
         intervals.add(new double[]{interval.getStartSeconds(), interval.getEndSeconds()});
      }

      intervals.add(new double[]{newStart, newEnd});
      intervals.sort(Comparator.comparingDouble((item) -> item[0]));
      List<double[]> merged = new ArrayList();

      for(double[] interval : intervals) {
         if (merged.isEmpty()) {
            merged.add(new double[]{interval[0], interval[1]});
         } else {
            double[] last = (double[])merged.get(merged.size() - 1);
            if (interval[0] <= last[1]) {
               last[1] = Math.max(last[1], interval[1]);
            } else {
               merged.add(new double[]{interval[0], interval[1]});
            }
         }
      }

      return merged;
   }

   private boolean isExpired(LearningSession session, Instant now) {
      return now.isAfter(session.getLastActivityAt().plus(SESSION_TTL));
   }

   private boolean isCompleted(double covered, double duration) {
      return duration > (double)0.0F && covered > (double)0.0F && covered * (double)100.0F / duration >= (double)90.0F;
   }

   private User currentUser(String username) {
      return (User)this.userRepository.findByUsername(username).orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "User not found"));
   }

   private void requireEnrollment(Long studentId, Long courseId) {
      if (!this.enrollmentRepository.existsByStudentIdAndCourseId(studentId, courseId)) {
         throw new BusinessException(ErrorCode.ENROLLMENT_REQUIRED, "Enrollment required to access learning progress");
      }
   }

   private Video requireVideoInCourse(Long courseId, Long videoId) {
      Video video = (Video)this.videoRepository.findById(videoId).orElse((Object)null);
      Chapter chapter = video == null ? null : (Chapter)this.chapterRepository.findById(video.getChapterId()).orElse((Object)null);
      if (video != null && chapter != null && chapter.getCourseId().equals(courseId)) {
         return video;
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "videoId: does not belong to courseId");
      }
   }

   private void validateFiniteFields(ProgressRequests.EventCreate request) {
      if (request.fromSeconds() == null || !Double.isFinite(request.fromSeconds()) || request.toSeconds() == null || !Double.isFinite(request.toSeconds()) || request.positionSeconds() == null || !Double.isFinite(request.positionSeconds()) || request.activeSeconds() == null || !Double.isFinite(request.activeSeconds()) || request.playbackRate() == null || !Double.isFinite(request.playbackRate())) {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "All progress event numeric fields must be finite");
      }
   }

   private void validateEventBounds(ProgressRequests.EventCreate request, int durationSeconds) {
      double duration = (double)durationSeconds;
      if (!(request.playbackRate() < (double)0.5F) && !(request.playbackRate() > (double)2.0F)) {
         if (!(request.activeSeconds() < (double)0.0F) && !(request.activeSeconds() > (double)30.0F)) {
            if (!(request.fromSeconds() < (double)0.0F) && !(request.fromSeconds() > duration) && !(request.toSeconds() < (double)0.0F) && !(request.toSeconds() > duration) && !(request.positionSeconds() < (double)0.0F) && !(request.positionSeconds() > duration)) {
               if (request.toSeconds() < request.fromSeconds()) {
                  throw new BusinessException(ErrorCode.VALIDATION_ERROR, "toSeconds: must be >= fromSeconds");
               } else {
                  double span = request.toSeconds() - request.fromSeconds();
                  if (request.activeSeconds() > (double)0.0F && span <= (double)0.0F) {
                     throw new BusinessException(ErrorCode.VALIDATION_ERROR, "toSeconds: must advance while playing");
                  } else {
                     double allowedSpan = request.activeSeconds() * request.playbackRate() + (double)1.0F;
                     if (span > allowedSpan + 1.0E-6) {
                        throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Playback interval exceeds activeSeconds * playbackRate + 1s tolerance");
                     }
                  }
               }
            } else {
               throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Seconds must be within the video duration");
            }
         } else {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "activeSeconds: must be between 0 and 30");
         }
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "playbackRate: must be between 0.5 and 2");
      }
   }

   private String eventDigest(ProgressRequests.EventCreate request) {
      Long var10000 = request.sessionId();
      return RequestDigest.sha256("session=" + var10000 + "|seq=" + request.sequence() + "|from=" + RequestDigest.number(request.fromSeconds()) + "|to=" + RequestDigest.number(request.toSeconds()) + "|pos=" + RequestDigest.number(request.positionSeconds()) + "|active=" + RequestDigest.number(request.activeSeconds()) + "|rate=" + RequestDigest.number(request.playbackRate()));
   }

   private ProgressResponses.SessionView toSessionView(LearningSession session) {
      return new ProgressResponses.SessionView(session.getId(), session.getCourseId(), session.getVideoId(), session.getStatus().name(), session.getCreatedAt(), session.getLastActivityAt(), session.getLastActivityAt().plus(SESSION_TTL));
   }

   private ProgressResponses.EventReceipt toReceipt(ProgressEvent event, boolean replayed) {
      return new ProgressResponses.EventReceipt(event.getId(), event.getSessionId(), event.getCourseId(), event.getVideoId(), event.getSequence(), event.getFromSeconds(), event.getToSeconds(), event.getPositionSeconds(), event.getActiveSeconds(), event.getPlaybackRate(), event.getReceivedAt(), replayed);
   }

   private Instant now() {
      return Instant.now(this.clock).truncatedTo(ChronoUnit.MICROS);
   }

   private static double clamp(double value, double min, double max) {
      return Math.min(max, Math.max(min, value));
   }

   private static double round3(double value) {
      return (double)Math.round(value * (double)1000.0F) / (double)1000.0F;
   }

   private static double round2(double value) {
      return (double)Math.round(value * (double)100.0F) / (double)100.0F;
   }

   @Generated
   public StudentLearningService(final Clock clock, final UserRepository userRepository, final CourseRepository courseRepository, final ChapterRepository chapterRepository, final VideoRepository videoRepository, final EnrollmentRepository enrollmentRepository, final LearningSessionRepository sessionRepository, final ProgressEventRepository eventRepository, final VideoProgressRepository progressRepository, final WatchedIntervalRepository intervalRepository) {
      this.clock = clock;
      this.userRepository = userRepository;
      this.courseRepository = courseRepository;
      this.chapterRepository = chapterRepository;
      this.videoRepository = videoRepository;
      this.enrollmentRepository = enrollmentRepository;
      this.sessionRepository = sessionRepository;
      this.eventRepository = eventRepository;
      this.progressRepository = progressRepository;
      this.intervalRepository = intervalRepository;
   }
}
