package com.oceanmooc.backend.student;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StudentLearningService {

    static final Duration SESSION_TTL = Duration.ofMinutes(10);
    static final double COMPLETION_THRESHOLD_PERCENT = 90.0;
    private static final double WALL_CLOCK_TOLERANCE_SECONDS = 2.0;
    private static final double RATE_TOLERANCE_SECONDS = 1.0;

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
    public ProgressResponses.SessionView createSession(
            String username,
            ProgressRequests.SessionCreate request
    ) {
        User student = currentUser(username);
        if (request == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "request body is required");
        }
        if (request.courseId() == null || request.courseId() <= 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "courseId: must be positive");
        }
        if (request.videoId() == null || request.videoId() <= 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "videoId: must be positive");
        }
        // Serialize session replacement per student in the database.
        userRepository.findByIdForUpdate(student.getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "User not found"));
        Course course = courseRepository.findById(request.courseId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
        if (course.getStatus() != CourseStatus.PUBLISHED) {
            throw new BusinessException(
                    ErrorCode.COURSE_STATE_CONFLICT,
                    "Only published courses can accept learning sessions"
            );
        }
        requireEnrollment(student.getId(), course.getId());
        Video video = requireVideoInCourse(course.getId(), request.videoId());
        if (video.getResourceStatus() != ResourceStatus.VALID) {
            throw new BusinessException(
                    ErrorCode.COURSE_STATE_CONFLICT,
                    "Video is not available for learning"
            );
        }

        Instant now = now();
        List<LearningSession> active =
                sessionRepository.findByStudentIdAndStatus(student.getId(), LearningSessionStatus.ACTIVE);
        for (LearningSession existing : active) {
            existing.setStatus(isExpired(existing, now)
                    ? LearningSessionStatus.EXPIRED
                    : LearningSessionStatus.INVALIDATED);
            existing.setInvalidatedAt(now);
            existing.setActiveStudentId(null);
        }
        if (!active.isEmpty()) {
            sessionRepository.saveAllAndFlush(active);
        }

        LearningSession session = LearningSession.builder()
                .studentId(student.getId())
                .courseId(course.getId())
                .videoId(video.getId())
                .status(LearningSessionStatus.ACTIVE)
                .activeStudentId(student.getId())
                .activeSecondsTotal(0)
                .maxSequence(0)
                .createdAt(now)
                .lastActivityAt(now)
                .build();
        return toSessionView(sessionRepository.saveAndFlush(session));
    }

    @Transactional
    public ProgressResponses.EventReceipt submitEvent(
            String username,
            ProgressRequests.EventCreate request
    ) {
        User student = currentUser(username);
        if (request == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "request body is required");
        }
        if (request.sessionId() == null || request.sessionId() <= 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "sessionId: must be positive");
        }
        if (request.sequence() == null || request.sequence() <= 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "sequence: must be positive");
        }
        validateFiniteFields(request);
        String digest = eventDigest(request);

        LearningSession session = sessionRepository
                .findByIdAndStudentIdForUpdate(request.sessionId(), student.getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Learning session not found"));

        ProgressEvent existing = eventRepository
                .findBySessionIdAndSequence(session.getId(), request.sequence())
                .orElse(null);
        if (existing != null) {
            if (!existing.getPayloadDigest().equals(digest)) {
                throw new BusinessException(
                        ErrorCode.REQUEST_CONFLICT,
                        "sequence already used with a different payload"
                );
            }
            return toReceipt(existing, true);
        }

        Instant now = now();
        if (session.getStatus() != LearningSessionStatus.ACTIVE
                || isExpired(session, now)) {
            throw new BusinessException(
                    ErrorCode.SESSION_INVALID,
                    "Learning session is expired or no longer active"
            );
        }
        if (request.sequence() <= session.getMaxSequence()) {
            throw new BusinessException(
                    ErrorCode.SEQUENCE_CONFLICT,
                    "Out-of-order unseen sequence rejected"
            );
        }

        Course course = courseRepository.findById(session.getCourseId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
        if (course.getStatus() != CourseStatus.PUBLISHED) {
            throw new BusinessException(
                    ErrorCode.COURSE_STATE_CONFLICT,
                    "Only published courses accept progress events"
            );
        }
        requireEnrollment(student.getId(), course.getId());
        Video video = videoRepository.findById(session.getVideoId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Video not found"));
        if (video.getResourceStatus() != ResourceStatus.VALID) {
            throw new BusinessException(
                    ErrorCode.COURSE_STATE_CONFLICT,
                    "Video is not available for learning"
            );
        }

        validateEventBounds(request, video.getDurationSeconds());
        double elapsed = Duration.between(session.getCreatedAt(), now).toMillis() / 1000.0;
        if (session.getActiveSecondsTotal() + request.activeSeconds()
                > elapsed + WALL_CLOCK_TOLERANCE_SECONDS + 0.000001) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "activeSeconds exceeds session wall-clock duration"
            );
        }

        VideoProgress progress = progressRepository
                .findForUpdate(student.getId(), video.getId())
                .orElseGet(() -> progressRepository.saveAndFlush(VideoProgress.builder()
                        .studentId(student.getId())
                        .courseId(course.getId())
                        .videoId(video.getId())
                        .lastPositionSeconds(0)
                        .coveredSeconds(0)
                        .activeSecondsTotal(0)
                        .updatedAt(now)
                        .build()));

        ProgressEvent event = eventRepository.saveAndFlush(ProgressEvent.builder()
                .sessionId(session.getId())
                .studentId(student.getId())
                .courseId(course.getId())
                .videoId(video.getId())
                .sequence(request.sequence())
                .fromSeconds(request.fromSeconds())
                .toSeconds(request.toSeconds())
                .positionSeconds(request.positionSeconds())
                .activeSeconds(request.activeSeconds())
                .playbackRate(request.playbackRate())
                .payloadDigest(digest)
                .receivedAt(now)
                .build());

        progress.setLastPositionSeconds(request.positionSeconds());
        progress.setActiveSecondsTotal(progress.getActiveSecondsTotal() + request.activeSeconds());
        if (request.activeSeconds() > 0 && request.toSeconds() > request.fromSeconds()) {
            List<WatchedInterval> existingIntervals =
                    intervalRepository.findByVideoProgressIdOrderByStartSecondsAscIdAsc(progress.getId());
            List<double[]> merged = mergeIntervals(existingIntervals, request.fromSeconds(), request.toSeconds());
            intervalRepository.deleteAllByProgressId(progress.getId());
            intervalRepository.flush();
            List<WatchedInterval> replacement = new ArrayList<>();
            double covered = 0;
            for (double[] interval : merged) {
                covered += interval[1] - interval[0];
                replacement.add(WatchedInterval.builder()
                        .videoProgressId(progress.getId())
                        .startSeconds(interval[0])
                        .endSeconds(interval[1])
                        .build());
            }
            intervalRepository.saveAllAndFlush(replacement);
            progress.setCoveredSeconds(Math.min(covered, video.getDurationSeconds()));
        }
        progress.setUpdatedAt(now);
        progressRepository.save(progress);

        session.setMaxSequence(request.sequence());
        session.setLastActivityAt(now);
        session.setActiveSecondsTotal(session.getActiveSecondsTotal() + request.activeSeconds());
        sessionRepository.save(session);
        return toReceipt(event, false);
    }

    @Transactional(readOnly = true)
    public ProgressResponses.EventReceipt getEvent(
            String username,
            Long sessionId,
            int sequence
    ) {
        User student = currentUser(username);
        if (sessionId == null || sessionId <= 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "sessionId: must be positive");
        }
        if (sequence <= 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "sequence: must be positive");
        }
        LearningSession session = sessionRepository.findByIdAndStudentId(sessionId, student.getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Learning session not found"));
        ProgressEvent event = eventRepository.findBySessionIdAndSequence(session.getId(), sequence)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Progress event not found"));
        return toReceipt(event, true);
    }

    @Transactional(readOnly = true)
    public ProgressResponses.CourseProgressView getCourseProgress(
            String username,
            Long courseId
    ) {
        User student = currentUser(username);
        if (courseId == null || courseId <= 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "courseId: must be positive");
        }
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
        requireEnrollment(student.getId(), course.getId());

        Map<Long, VideoProgress> progressByVideo = new HashMap<>();
        for (VideoProgress progress
                : progressRepository.findByStudentIdAndCourseId(student.getId(), course.getId())) {
            progressByVideo.put(progress.getVideoId(), progress);
        }

        List<ProgressResponses.VideoProgressView> videos = new ArrayList<>();
        int totalDuration = 0;
        double totalCovered = 0;
        double totalActive = 0;
        for (Chapter chapter
                : chapterRepository.findByCourseIdOrderBySortOrderAscIdAsc(course.getId())) {
            for (Video video : videoRepository.findByChapterIdOrderBySortOrderAscIdAsc(chapter.getId())) {
                VideoProgress progress = progressByVideo.get(video.getId());
                int duration = video.getDurationSeconds();
                totalDuration += duration;
                double covered = progress == null
                        ? 0
                        : clamp(progress.getCoveredSeconds(), 0, duration);
                double active = progress == null ? 0 : Math.max(0, progress.getActiveSecondsTotal());
                totalCovered += covered;
                totalActive += active;
                double percent = duration <= 0 ? 0 : clamp(covered * 100.0 / duration, 0, 100);
                videos.add(new ProgressResponses.VideoProgressView(
                        video.getId(),
                        chapter.getId(),
                        video.getTitle(),
                        duration,
                        round3(covered),
                        round2(percent),
                        isCompleted(covered, duration),
                        progress == null ? 0 : round3(progress.getLastPositionSeconds()),
                        round3(active),
                        progress == null ? null : progress.getUpdatedAt()
                ));
            }
        }
        double coursePercent = totalDuration <= 0
                ? 0
                : clamp(totalCovered * 100.0 / totalDuration, 0, 100);
        return new ProgressResponses.CourseProgressView(
                course.getId(),
                course.getCourseName(),
                videos.size(),
                totalDuration,
                round3(totalCovered),
                round2(coursePercent),
                isCompleted(totalCovered, totalDuration),
                round3(totalActive),
                COMPLETION_THRESHOLD_PERCENT,
                videos
        );
    }

    static List<double[]> mergeIntervals(
            List<WatchedInterval> existing,
            double newStart,
            double newEnd
    ) {
        List<double[]> intervals = new ArrayList<>();
        for (WatchedInterval interval : existing) {
            intervals.add(new double[]{interval.getStartSeconds(), interval.getEndSeconds()});
        }
        intervals.add(new double[]{newStart, newEnd});
        intervals.sort(Comparator.comparingDouble(item -> item[0]));
        List<double[]> merged = new ArrayList<>();
        for (double[] interval : intervals) {
            if (merged.isEmpty()) {
                merged.add(new double[]{interval[0], interval[1]});
                continue;
            }
            double[] last = merged.get(merged.size() - 1);
            if (interval[0] <= last[1]) {
                last[1] = Math.max(last[1], interval[1]);
            } else {
                merged.add(new double[]{interval[0], interval[1]});
            }
        }
        return merged;
    }

    private boolean isExpired(LearningSession session, Instant now) {
        return now.isAfter(session.getLastActivityAt().plus(SESSION_TTL));
    }

    private boolean isCompleted(double covered, double duration) {
        return duration > 0 && covered > 0 && covered * 100.0 / duration >= COMPLETION_THRESHOLD_PERCENT;
    }

    private User currentUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "User not found"));
    }

    private void requireEnrollment(Long studentId, Long courseId) {
        if (!enrollmentRepository.existsByStudentIdAndCourseId(studentId, courseId)) {
            throw new BusinessException(
                    ErrorCode.ENROLLMENT_REQUIRED,
                    "Enrollment required to access learning progress"
            );
        }
    }

    private Video requireVideoInCourse(Long courseId, Long videoId) {
        Video video = videoRepository.findById(videoId).orElse(null);
        Chapter chapter = video == null
                ? null
                : chapterRepository.findById(video.getChapterId()).orElse(null);
        if (video == null || chapter == null || !chapter.getCourseId().equals(courseId)) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "videoId: does not belong to courseId"
            );
        }
        return video;
    }

    private void validateFiniteFields(ProgressRequests.EventCreate request) {
        if (request.fromSeconds() == null
                || !Double.isFinite(request.fromSeconds())
                || request.toSeconds() == null
                || !Double.isFinite(request.toSeconds())
                || request.positionSeconds() == null
                || !Double.isFinite(request.positionSeconds())
                || request.activeSeconds() == null
                || !Double.isFinite(request.activeSeconds())
                || request.playbackRate() == null
                || !Double.isFinite(request.playbackRate())) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "All progress event numeric fields must be finite"
            );
        }
    }

    private void validateEventBounds(ProgressRequests.EventCreate request, int durationSeconds) {
        double duration = durationSeconds;
        if (request.playbackRate() < 0.5 || request.playbackRate() > 2.0) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "playbackRate: must be between 0.5 and 2"
            );
        }
        if (request.activeSeconds() < 0 || request.activeSeconds() > 30) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "activeSeconds: must be between 0 and 30"
            );
        }
        if (request.fromSeconds() < 0 || request.fromSeconds() > duration
                || request.toSeconds() < 0 || request.toSeconds() > duration
                || request.positionSeconds() < 0 || request.positionSeconds() > duration) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "Seconds must be within the video duration"
            );
        }
        if (request.toSeconds() < request.fromSeconds()) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "toSeconds: must be >= fromSeconds"
            );
        }
        double span = request.toSeconds() - request.fromSeconds();
        if (request.activeSeconds() > 0 && span <= 0) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "toSeconds: must advance while playing"
            );
        }
        double allowedSpan = request.activeSeconds() * request.playbackRate()
                + RATE_TOLERANCE_SECONDS;
        if (span > allowedSpan + 0.000001) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "Playback interval exceeds activeSeconds * playbackRate + 1s tolerance"
            );
        }
    }

    private String eventDigest(ProgressRequests.EventCreate request) {
        return RequestDigest.sha256(
                "session=" + request.sessionId()
                        + "|seq=" + request.sequence()
                        + "|from=" + RequestDigest.number(request.fromSeconds())
                        + "|to=" + RequestDigest.number(request.toSeconds())
                        + "|pos=" + RequestDigest.number(request.positionSeconds())
                        + "|active=" + RequestDigest.number(request.activeSeconds())
                        + "|rate=" + RequestDigest.number(request.playbackRate())
        );
    }

    private ProgressResponses.SessionView toSessionView(LearningSession session) {
        return new ProgressResponses.SessionView(
                session.getId(),
                session.getCourseId(),
                session.getVideoId(),
                session.getStatus().name(),
                session.getCreatedAt(),
                session.getLastActivityAt(),
                session.getLastActivityAt().plus(SESSION_TTL)
        );
    }

    private ProgressResponses.EventReceipt toReceipt(ProgressEvent event, boolean replayed) {
        return new ProgressResponses.EventReceipt(
                event.getId(),
                event.getSessionId(),
                event.getCourseId(),
                event.getVideoId(),
                event.getSequence(),
                event.getFromSeconds(),
                event.getToSeconds(),
                event.getPositionSeconds(),
                event.getActiveSeconds(),
                event.getPlaybackRate(),
                event.getReceivedAt(),
                replayed
        );
    }

    private Instant now() {
        return Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
    }

    private static double clamp(double value, double min, double max) {
        return Math.min(max, Math.max(min, value));
    }

    private static double round3(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
