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
import com.oceanmooc.backend.course.dto.PageResponse;
import com.oceanmooc.backend.student.dto.NoteRequests;
import com.oceanmooc.backend.student.dto.NoteResponses;
import com.oceanmooc.backend.student.dto.StudentCourseResponses;
import com.oceanmooc.backend.user.User;
import com.oceanmooc.backend.user.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.Generated;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StudentNoteService {
   private static final int MAX_TEXT_LENGTH = 5000;
   private static final int MAX_KEYWORD_LENGTH = 100;
   private static final int MAX_REQUEST_ID_LENGTH = 128;
   private final Clock clock;
   private final NoteRepository noteRepository;
   private final UserRepository userRepository;
   private final CourseRepository courseRepository;
   private final ChapterRepository chapterRepository;
   private final VideoRepository videoRepository;
   private final EnrollmentRepository enrollmentRepository;

   @Transactional(
      readOnly = true
   )
   public PageResponse<NoteResponses.NoteView> list(String username, Long courseId, Long videoId, String keyword, int page, int size) {
      User student = this.currentUser(username);
      this.validatePage(page, size);
      if (courseId != null && courseId > 0L) {
         if (videoId != null) {
            this.validateVideoForCourse(courseId, videoId);
         }

         String pattern = this.keywordPattern(keyword);
         Pageable pageable = PageRequest.of(page, size);
         Page<Note> result = this.noteRepository.search(student.getId(), courseId, videoId, pattern, pageable);
         Map<Long, Video> videos = this.loadVideos(result.getContent());
         List<NoteResponses.NoteView> items = result.getContent().stream().map((note) -> this.toView(note, (Video)videos.get(note.getVideoId()))).toList();
         return PageResponse.<NoteResponses.NoteView>of(items, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "courseId: must be positive");
      }
   }

   @Transactional(
      readOnly = true
   )
   public NoteResponses.NoteView get(String username, Long noteId) {
      User student = this.currentUser(username);
      Note note = this.requireOwnedNote(student.getId(), noteId);
      return this.toView(note, (Video)this.videoRepository.findById(note.getVideoId()).orElse((Object)null));
   }

   @Transactional(
      readOnly = true
   )
   public NoteResponses.NoteView getByRequest(String username, String requestId) {
      User student = this.currentUser(username);
      String normalized = this.validateRequestId(requestId);
      Note note = (Note)this.noteRepository.findByStudentIdAndRequestId(student.getId(), normalized).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Note not found"));
      return this.toView(note, (Video)this.videoRepository.findById(note.getVideoId()).orElse((Object)null));
   }

   @Transactional
   public NoteResponses.NoteView create(String username, NoteRequests.Create request) {
      User student = this.currentUser(username);
      if (request == null) {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "request body is required");
      } else {
         String requestId = this.validateRequestId(request.requestId());
         if (request.courseId() != null && request.courseId() > 0L) {
            if (request.videoId() != null && request.videoId() > 0L) {
               String text = this.validateText(request.text());
               if (request.timestampSeconds() != null && Double.isFinite(request.timestampSeconds())) {
                  Long var10000 = request.courseId();
                  String digest = RequestDigest.sha256("course=" + var10000 + "|video=" + request.videoId() + "|ts=" + RequestDigest.number(request.timestampSeconds()) + "|text=" + text);
                  this.userRepository.findByIdForUpdate(student.getId()).orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "User not found"));
                  Note existing = (Note)this.noteRepository.findByStudentIdAndRequestId(student.getId(), requestId).orElse((Object)null);
                  if (existing != null) {
                     if (!digest.equals(existing.getRequestDigest())) {
                        throw new BusinessException(ErrorCode.REQUEST_CONFLICT, "requestId already used with a different payload");
                     } else {
                        return this.toView(existing, (Video)this.videoRepository.findById(existing.getVideoId()).orElse((Object)null));
                     }
                  } else {
                     Course course = (Course)this.courseRepository.findById(request.courseId()).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
                     if (course.getStatus() != CourseStatus.PUBLISHED) {
                        throw new BusinessException(ErrorCode.COURSE_STATE_CONFLICT, "Only published courses can accept new notes");
                     } else {
                        Video video = this.requireVideoInCourse(request.courseId(), request.videoId());
                        Chapter chapter = (Chapter)this.chapterRepository.findById(video.getChapterId()).orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_ERROR, "videoId: chapter not found"));
                        this.requireEnrollment(student.getId(), course.getId());
                        this.validateTimestamp(request.timestampSeconds(), video.getDurationSeconds());
                        Instant now = Instant.now(this.clock).truncatedTo(ChronoUnit.MICROS);
                        Note note = Note.builder().studentId(student.getId()).courseId(course.getId()).chapterId(chapter.getId()).videoId(video.getId()).timestampSeconds(request.timestampSeconds()).text(text).version(0L).createdAt(now).updatedAt(now).requestId(requestId).requestDigest(digest).build();
                        return this.toView((Note)this.noteRepository.saveAndFlush(note), video);
                     }
                  }
               } else {
                  throw new BusinessException(ErrorCode.VALIDATION_ERROR, "timestampSeconds: must be a finite number");
               }
            } else {
               throw new BusinessException(ErrorCode.VALIDATION_ERROR, "videoId: must be positive");
            }
         } else {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "courseId: must be positive");
         }
      }
   }

   @Transactional
   public NoteResponses.NoteView update(String username, Long noteId, NoteRequests.Update request) {
      User student = this.currentUser(username);
      if (request == null) {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "request body is required");
      } else {
         Note note = this.requireOwnedNote(student.getId(), noteId);
         if (request.version() == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "version is required");
         } else if (!Objects.equals(note.getVersion(), request.version())) {
            throw new BusinessException(ErrorCode.VERSION_CONFLICT, "Note version conflict");
         } else {
            Video video = (Video)this.videoRepository.findById(note.getVideoId()).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Video not found"));
            String text = this.validateText(request.text());
            this.validateTimestamp(request.timestampSeconds(), video.getDurationSeconds());
            note.setText(text);
            note.setTimestampSeconds(request.timestampSeconds());
            note.setUpdatedAt(Instant.now(this.clock).truncatedTo(ChronoUnit.MICROS));
            return this.toView((Note)this.noteRepository.saveAndFlush(note), video);
         }
      }
   }

   @Transactional
   public void delete(String username, Long noteId) {
      User student = this.currentUser(username);
      Note note = this.requireOwnedNote(student.getId(), noteId);
      this.noteRepository.delete(note);
      this.noteRepository.flush();
   }

   @Transactional(
      readOnly = true
   )
   public NoteResponses.PlaybackTarget playbackTarget(String username, Long noteId) {
      User student = this.currentUser(username);
      Note note = this.requireOwnedNote(student.getId(), noteId);
      Video video = (Video)this.videoRepository.findById(note.getVideoId()).orElse((Object)null);
      Chapter chapter = video == null ? null : (Chapter)this.chapterRepository.findById(video.getChapterId()).orElse((Object)null);
      Course course = (Course)this.courseRepository.findById(note.getCourseId()).orElse((Object)null);
      StudentCourseResponses.VideoAccess media = null;
      String reason;
      if (course != null && course.getStatus() == CourseStatus.PUBLISHED) {
         if (!this.enrollmentRepository.existsByStudentIdAndCourseId(student.getId(), course.getId())) {
            reason = "ENROLLMENT_REQUIRED";
         } else if (video != null && chapter != null && Objects.equals(chapter.getCourseId(), course.getId()) && video.getResourceStatus() == ResourceStatus.VALID) {
            reason = null;
            media = new StudentCourseResponses.VideoAccess(video.getId(), chapter.getId(), course.getId(), chapter.getTitle(), course.getCourseName(), video.getTitle(), video.getUrl(), video.getDurationSeconds(), video.getResourceStatus());
         } else {
            reason = "VIDEO_UNAVAILABLE";
         }
      } else {
         reason = "COURSE_UNAVAILABLE";
      }

      return new NoteResponses.PlaybackTarget(note.getId(), note.getCourseId(), note.getChapterId(), note.getVideoId(), video == null ? null : video.getTitle(), note.getTimestampSeconds(), note.getText(), reason == null, reason, media);
   }

   private Note requireOwnedNote(Long studentId, Long noteId) {
      return (Note)this.noteRepository.findByIdAndStudentId(noteId, studentId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Note not found"));
   }

   private User currentUser(String username) {
      return (User)this.userRepository.findByUsername(username).orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "User not found"));
   }

   private void requireEnrollment(Long studentId, Long courseId) {
      if (!this.enrollmentRepository.existsByStudentIdAndCourseId(studentId, courseId)) {
         throw new BusinessException(ErrorCode.ENROLLMENT_REQUIRED, "Enrollment required to create notes");
      }
   }

   private void validateVideoForCourse(Long courseId, Long videoId) {
      if (videoId != null && videoId > 0L) {
         this.requireVideoInCourse(courseId, videoId);
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "videoId: must be positive");
      }
   }

   private Video requireVideoInCourse(Long courseId, Long videoId) {
      Video video = (Video)this.videoRepository.findById(videoId).orElse((Object)null);
      Chapter chapter = video == null ? null : (Chapter)this.chapterRepository.findById(video.getChapterId()).orElse((Object)null);
      if (video != null && chapter != null && Objects.equals(chapter.getCourseId(), courseId)) {
         return video;
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "videoId: does not belong to courseId");
      }
   }

   private String validateRequestId(String requestId) {
      if (requestId != null && !requestId.isBlank()) {
         String trimmed = requestId.trim();
         if (trimmed.length() > 128) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "requestId: must be at most 128 characters");
         } else {
            return trimmed;
         }
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "requestId: must not be blank");
      }
   }

   private String validateText(String text) {
      if (text != null && !text.isBlank()) {
         String trimmed = text.trim();
         if (trimmed.length() > 5000) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "text: must be at most 5000 characters");
         } else {
            return trimmed;
         }
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "text: must not be blank");
      }
   }

   private void validateTimestamp(Double timestampSeconds, int durationSeconds) {
      if (timestampSeconds != null && Double.isFinite(timestampSeconds)) {
         if (timestampSeconds < (double)0.0F || timestampSeconds > (double)durationSeconds) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "timestampSeconds: must be between 0 and video duration");
         }
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "timestampSeconds: must be a finite number");
      }
   }

   private void validatePage(int page, int size) {
      if (page < 0) {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "page: must be >= 0");
      } else if (size < 1 || size > 100) {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "size: must be between 1 and 100");
      }
   }

   private String keywordPattern(String keyword) {
      if (keyword != null && !keyword.isBlank()) {
         String trimmed = keyword.trim();
         if (trimmed.length() > 100) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "keyword: must be at most 100 characters");
         } else {
            String escaped = trimmed.toLowerCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_");
            return "%" + escaped + "%";
         }
      } else {
         return null;
      }
   }

   private Map<Long, Video> loadVideos(Collection<Note> notes) {
      if (notes.isEmpty()) {
         return Map.of();
      } else {
         Set<Long> ids = new HashSet();

         for(Note note : notes) {
            ids.add(note.getVideoId());
         }

         Map<Long, Video> result = new HashMap();

         for(Video video : this.videoRepository.findAllById(ids)) {
            result.put(video.getId(), video);
         }

         return result;
      }
   }

   private NoteResponses.NoteView toView(Note note, Video video) {
      return new NoteResponses.NoteView(note.getId(), note.getStudentId(), note.getCourseId(), note.getChapterId(), note.getVideoId(), video == null ? null : video.getTitle(), note.getTimestampSeconds(), note.getText(), note.getCreatedAt(), note.getUpdatedAt(), note.getVersion(), note.getRequestId());
   }

   @Generated
   public StudentNoteService(final Clock clock, final NoteRepository noteRepository, final UserRepository userRepository, final CourseRepository courseRepository, final ChapterRepository chapterRepository, final VideoRepository videoRepository, final EnrollmentRepository enrollmentRepository) {
      this.clock = clock;
      this.noteRepository = noteRepository;
      this.userRepository = userRepository;
      this.courseRepository = courseRepository;
      this.chapterRepository = chapterRepository;
      this.videoRepository = videoRepository;
      this.enrollmentRepository = enrollmentRepository;
   }
}
