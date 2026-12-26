package com.oceanmooc.backend.student;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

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
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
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

    @Transactional(readOnly = true)
    public PageResponse<NoteResponses.NoteView> list(
            String username,
            Long courseId,
            Long videoId,
            String keyword,
            int page,
            int size
    ) {
        User student = currentUser(username);
        validatePage(page, size);
        if (courseId == null || courseId <= 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "courseId: must be positive");
        }
        if (videoId != null) {
            validateVideoForCourse(courseId, videoId);
        }
        String pattern = keywordPattern(keyword);
        Pageable pageable = PageRequest.of(page, size);
        Page<Note> result = noteRepository.search(
                student.getId(),
                courseId,
                videoId,
                pattern,
                pageable
        );
        Map<Long, Video> videos = loadVideos(result.getContent());
        List<NoteResponses.NoteView> items = result.getContent().stream()
                .map(note -> toView(note, videos.get(note.getVideoId())))
                .toList();
        return PageResponse.of(
                items,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public NoteResponses.NoteView get(String username, Long noteId) {
        User student = currentUser(username);
        Note note = requireOwnedNote(student.getId(), noteId);
        return toView(note, videoRepository.findById(note.getVideoId()).orElse(null));
    }

    @Transactional(readOnly = true)
    public NoteResponses.NoteView getByRequest(String username, String requestId) {
        User student = currentUser(username);
        String normalized = validateRequestId(requestId);
        Note note = noteRepository.findByStudentIdAndRequestId(student.getId(), normalized)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Note not found"));
        return toView(note, videoRepository.findById(note.getVideoId()).orElse(null));
    }

    @Transactional
    public NoteResponses.NoteView create(String username, NoteRequests.Create request) {
        User student = currentUser(username);
        if (request == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "request body is required");
        }
        String requestId = validateRequestId(request.requestId());
        if (request.courseId() == null || request.courseId() <= 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "courseId: must be positive");
        }
        if (request.videoId() == null || request.videoId() <= 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "videoId: must be positive");
        }
        String text = validateText(request.text());
        if (request.timestampSeconds() == null || !Double.isFinite(request.timestampSeconds())) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "timestampSeconds: must be a finite number"
            );
        }
        String digest = RequestDigest.sha256(
                "course=" + request.courseId()
                        + "|video=" + request.videoId()
                        + "|ts=" + RequestDigest.number(request.timestampSeconds())
                        + "|text=" + text
        );

        // Serialize note creation per student so a requestId race cannot create duplicates.
        userRepository.findByIdForUpdate(student.getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "User not found"));
        Note existing = noteRepository
                .findByStudentIdAndRequestId(student.getId(), requestId)
                .orElse(null);
        if (existing != null) {
            if (!digest.equals(existing.getRequestDigest())) {
                throw new BusinessException(
                        ErrorCode.REQUEST_CONFLICT,
                        "requestId already used with a different payload"
                );
            }
            return toView(existing, videoRepository.findById(existing.getVideoId()).orElse(null));
        }

        Course course = courseRepository.findById(request.courseId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
        if (course.getStatus() != CourseStatus.PUBLISHED) {
            throw new BusinessException(
                    ErrorCode.COURSE_STATE_CONFLICT,
                    "Only published courses can accept new notes"
            );
        }
        Video video = requireVideoInCourse(request.courseId(), request.videoId());
        Chapter chapter = chapterRepository.findById(video.getChapterId())
                .orElseThrow(() -> new BusinessException(
                        ErrorCode.VALIDATION_ERROR,
                        "videoId: chapter not found"
                ));
        requireEnrollment(student.getId(), course.getId());
        validateTimestamp(request.timestampSeconds(), video.getDurationSeconds());
        Instant now = Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
        Note note = Note.builder()
                .studentId(student.getId())
                .courseId(course.getId())
                .chapterId(chapter.getId())
                .videoId(video.getId())
                .timestampSeconds(request.timestampSeconds())
                .text(text)
                .version(0L)
                .createdAt(now)
                .updatedAt(now)
                .requestId(requestId)
                .requestDigest(digest)
                .build();
        return toView(noteRepository.saveAndFlush(note), video);
    }

    @Transactional
    public NoteResponses.NoteView update(
            String username,
            Long noteId,
            NoteRequests.Update request
    ) {
        User student = currentUser(username);
        if (request == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "request body is required");
        }
        Note note = requireOwnedNote(student.getId(), noteId);
        if (request.version() == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "version is required");
        }
        if (!Objects.equals(note.getVersion(), request.version())) {
            throw new BusinessException(ErrorCode.VERSION_CONFLICT, "Note version conflict");
        }
        Video video = videoRepository.findById(note.getVideoId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Video not found"));
        String text = validateText(request.text());
        validateTimestamp(request.timestampSeconds(), video.getDurationSeconds());
        note.setText(text);
        note.setTimestampSeconds(request.timestampSeconds());
        note.setUpdatedAt(Instant.now(clock).truncatedTo(ChronoUnit.MICROS));
        return toView(noteRepository.saveAndFlush(note), video);
    }

    @Transactional
    public void delete(String username, Long noteId) {
        User student = currentUser(username);
        Note note = requireOwnedNote(student.getId(), noteId);
        noteRepository.delete(note);
        noteRepository.flush();
    }

    @Transactional(readOnly = true)
    public NoteResponses.PlaybackTarget playbackTarget(String username, Long noteId) {
        User student = currentUser(username);
        Note note = requireOwnedNote(student.getId(), noteId);
        Video video = videoRepository.findById(note.getVideoId()).orElse(null);
        Chapter chapter = video == null
                ? null
                : chapterRepository.findById(video.getChapterId()).orElse(null);
        Course course = courseRepository.findById(note.getCourseId()).orElse(null);
        String reason;
        StudentCourseResponses.VideoAccess media = null;
        if (course == null || course.getStatus() != CourseStatus.PUBLISHED) {
            reason = "COURSE_UNAVAILABLE";
        } else if (!enrollmentRepository.existsByStudentIdAndCourseId(
                student.getId(),
                course.getId()
        )) {
            reason = "ENROLLMENT_REQUIRED";
        } else if (video == null
                || chapter == null
                || !Objects.equals(chapter.getCourseId(), course.getId())
                || video.getResourceStatus() != ResourceStatus.VALID) {
            reason = "VIDEO_UNAVAILABLE";
        } else {
            reason = null;
            media = new StudentCourseResponses.VideoAccess(
                    video.getId(),
                    chapter.getId(),
                    course.getId(),
                    chapter.getTitle(),
                    course.getCourseName(),
                    video.getTitle(),
                    video.getUrl(),
                    video.getDurationSeconds(),
                    video.getResourceStatus()
            );
        }
        return new NoteResponses.PlaybackTarget(
                note.getId(),
                note.getCourseId(),
                note.getChapterId(),
                note.getVideoId(),
                video == null ? null : video.getTitle(),
                note.getTimestampSeconds(),
                note.getText(),
                reason == null,
                reason,
                media
        );
    }

    private Note requireOwnedNote(Long studentId, Long noteId) {
        return noteRepository.findByIdAndStudentId(noteId, studentId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Note not found"));
    }

    private User currentUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "User not found"));
    }

    private void requireEnrollment(Long studentId, Long courseId) {
        if (!enrollmentRepository.existsByStudentIdAndCourseId(studentId, courseId)) {
            throw new BusinessException(
                    ErrorCode.ENROLLMENT_REQUIRED,
                    "Enrollment required to create notes"
            );
        }
    }

    private void validateVideoForCourse(Long courseId, Long videoId) {
        if (videoId == null || videoId <= 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "videoId: must be positive");
        }
        requireVideoInCourse(courseId, videoId);
    }

    private Video requireVideoInCourse(Long courseId, Long videoId) {
        Video video = videoRepository.findById(videoId).orElse(null);
        Chapter chapter = video == null
                ? null
                : chapterRepository.findById(video.getChapterId()).orElse(null);
        if (video == null || chapter == null || !Objects.equals(chapter.getCourseId(), courseId)) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "videoId: does not belong to courseId"
            );
        }
        return video;
    }

    private String validateRequestId(String requestId) {
        if (requestId == null || requestId.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "requestId: must not be blank");
        }
        String trimmed = requestId.trim();
        if (trimmed.length() > MAX_REQUEST_ID_LENGTH) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "requestId: must be at most " + MAX_REQUEST_ID_LENGTH + " characters"
            );
        }
        return trimmed;
    }

    private String validateText(String text) {
        if (text == null || text.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "text: must not be blank");
        }
        String trimmed = text.trim();
        if (trimmed.length() > MAX_TEXT_LENGTH) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "text: must be at most " + MAX_TEXT_LENGTH + " characters"
            );
        }
        return trimmed;
    }

    private void validateTimestamp(Double timestampSeconds, int durationSeconds) {
        if (timestampSeconds == null || !Double.isFinite(timestampSeconds)) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "timestampSeconds: must be a finite number"
            );
        }
        if (timestampSeconds < 0 || timestampSeconds > durationSeconds) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "timestampSeconds: must be between 0 and video duration"
            );
        }
    }

    private void validatePage(int page, int size) {
        if (page < 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "page: must be >= 0");
        }
        if (size < 1 || size > 100) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "size: must be between 1 and 100"
            );
        }
    }

    private String keywordPattern(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String trimmed = keyword.trim();
        if (trimmed.length() > MAX_KEYWORD_LENGTH) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "keyword: must be at most " + MAX_KEYWORD_LENGTH + " characters"
            );
        }
        String escaped = trimmed.toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
        return "%" + escaped + "%";
    }

    private Map<Long, Video> loadVideos(Collection<Note> notes) {
        if (notes.isEmpty()) {
            return Map.of();
        }
        Set<Long> ids = new HashSet<>();
        for (Note note : notes) {
            ids.add(note.getVideoId());
        }
        Map<Long, Video> result = new HashMap<>();
        for (Video video : videoRepository.findAllById(ids)) {
            result.put(video.getId(), video);
        }
        return result;
    }

    private NoteResponses.NoteView toView(Note note, Video video) {
        return new NoteResponses.NoteView(
                note.getId(),
                note.getStudentId(),
                note.getCourseId(),
                note.getChapterId(),
                note.getVideoId(),
                video == null ? null : video.getTitle(),
                note.getTimestampSeconds(),
                note.getText(),
                note.getCreatedAt(),
                note.getUpdatedAt(),
                note.getVersion(),
                note.getRequestId()
        );
    }
}
