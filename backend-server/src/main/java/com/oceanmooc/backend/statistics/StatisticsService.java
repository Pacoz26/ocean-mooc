package com.oceanmooc.backend.statistics;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.oceanmooc.backend.audit.AuditAction;
import com.oceanmooc.backend.audit.AuditService;
import com.oceanmooc.backend.common.BusinessException;
import com.oceanmooc.backend.common.ErrorCode;
import com.oceanmooc.backend.course.Chapter;
import com.oceanmooc.backend.course.ChapterRepository;
import com.oceanmooc.backend.course.Course;
import com.oceanmooc.backend.course.CourseRepository;
import com.oceanmooc.backend.course.CourseStatus;
import com.oceanmooc.backend.course.Video;
import com.oceanmooc.backend.course.VideoRepository;
import com.oceanmooc.backend.course.dto.PageResponse;
import com.oceanmooc.backend.quiz.QuestionRepository;
import com.oceanmooc.backend.quiz.Quiz;
import com.oceanmooc.backend.quiz.QuizRepository;
import com.oceanmooc.backend.quiz.QuizSubmissionRepository;
import com.oceanmooc.backend.statistics.dto.StatisticsResponses;
import com.oceanmooc.backend.student.Enrollment;
import com.oceanmooc.backend.student.EnrollmentRepository;
import com.oceanmooc.backend.student.NoteRepository;
import com.oceanmooc.backend.student.ProgressEventRepository;
import com.oceanmooc.backend.student.VideoProgress;
import com.oceanmooc.backend.student.VideoProgressRepository;
import com.oceanmooc.backend.user.User;
import com.oceanmooc.backend.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StatisticsService {

    private static final double COMPLETION_THRESHOLD_PERCENT = 90.0;
    private static final int MAX_KEYWORD_LENGTH = 100;

    private final UserRepository userRepository;
    private final CourseRepository courseRepository;
    private final ChapterRepository chapterRepository;
    private final VideoRepository videoRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final VideoProgressRepository videoProgressRepository;
    private final ProgressEventRepository progressEventRepository;
    private final NoteRepository noteRepository;
    private final QuizRepository quizRepository;
    private final QuestionRepository questionRepository;
    private final QuizSubmissionRepository quizSubmissionRepository;
    private final AuditService auditService;

    // ---------------------------------------------------------------------
    // Student overview
    // ---------------------------------------------------------------------

    @Transactional(readOnly = true)
    public StatisticsResponses.StudentOverview studentOverview(String username) {
        User student = currentUser(username);
        List<Enrollment> enrollments =
                enrollmentRepository.findByStudentIdOrderByJoinedAtAscIdAsc(student.getId());
        if (enrollments.isEmpty()) {
            return new StatisticsResponses.StudentOverview(
                    student.getId(),
                    student.getUsername(),
                    student.getDisplayName(),
                    0,
                    0,
                    0,
                    0,
                    0,
                    List.of()
            );
        }
        List<Long> courseIds = enrollments.stream()
                .map(Enrollment::getCourseId)
                .distinct()
                .toList();
        Map<Long, Course> courses = courseRepository.findAllById(courseIds).stream()
                .collect(Collectors.toMap(Course::getId, Function.identity()));
        List<Long> existingCourseIds = courseIds.stream().filter(courses::containsKey).toList();
        if (existingCourseIds.isEmpty()) {
            return new StatisticsResponses.StudentOverview(
                    student.getId(),
                    student.getUsername(),
                    student.getDisplayName(),
                    0,
                    0,
                    0,
                    0,
                    0,
                    List.of()
            );
        }

        List<Chapter> chapters =
                chapterRepository.findByCourseIdInOrderByCourseIdAscSortOrderAscIdAsc(existingCourseIds);
        Map<Long, List<Chapter>> chaptersByCourse = chapters.stream()
                .collect(Collectors.groupingBy(Chapter::getCourseId));
        Map<Long, List<Long>> chapterIdsByCourse = new HashMap<>();
        for (Chapter chapter : chapters) {
            chapterIdsByCourse.computeIfAbsent(chapter.getCourseId(), ignored -> new ArrayList<>())
                    .add(chapter.getId());
        }
        Map<Long, Chapter> chapterById = chapters.stream()
                .collect(Collectors.toMap(Chapter::getId, Function.identity()));
        List<Long> chapterIds = chapters.stream().map(Chapter::getId).toList();
        List<Video> videos = chapterIds.isEmpty()
                ? List.of()
                : videoRepository.findByChapterIdInOrderByChapterIdAscSortOrderAscIdAsc(chapterIds);
        Map<Long, List<Video>> videosByChapter = videos.stream()
                .collect(Collectors.groupingBy(Video::getChapterId));
        Map<Long, Video> videoById = videos.stream()
                .collect(Collectors.toMap(Video::getId, Function.identity()));
        Map<Long, Long> videoToCourse = new HashMap<>();
        for (Chapter chapter : chapters) {
            for (Video video : videosByChapter.getOrDefault(chapter.getId(), List.of())) {
                videoToCourse.put(video.getId(), chapter.getCourseId());
            }
        }
        Map<Long, List<Video>> videosByCourse = new HashMap<>();
        for (Video video : videos) {
            Long courseId = videoToCourse.get(video.getId());
            if (courseId != null) {
                videosByCourse.computeIfAbsent(courseId, ignored -> new ArrayList<>()).add(video);
            }
        }

        List<Quiz> quizzes = quizRepository.findByCourseIdIn(existingCourseIds);
        Map<Long, List<Quiz>> quizzesByCourse = quizzes.stream()
                .collect(Collectors.groupingBy(Quiz::getCourseId));
        Map<Long, QuestionMeta> questionMeta = loadQuestionMeta(
                quizzes.stream().map(Quiz::getId).toList()
        );

        List<VideoProgress> progressRows = videoProgressRepository.findByStudentId(student.getId());
        Map<Long, Map<Long, VideoProgress>> progressByCourseVideo = new HashMap<>();
        for (VideoProgress progress : progressRows) {
            Long courseId = videoToCourse.get(progress.getVideoId());
            if (courseId == null) {
                continue;
            }
            progressByCourseVideo
                    .computeIfAbsent(courseId, ignored -> new HashMap<>())
                    .put(progress.getVideoId(), progress);
        }

        Map<Long, Map<Long, Double>> activeByCourseVideo = new HashMap<>();
        for (Object[] row : progressEventRepository.sumActiveByCourseVideoForStudent(student.getId())) {
            long courseId = ((Number) row[0]).longValue();
            long videoId = ((Number) row[1]).longValue();
            double seconds = ((Number) row[2]).doubleValue();
            activeByCourseVideo.computeIfAbsent(courseId, ignored -> new HashMap<>())
                    .merge(videoId, seconds, Double::sum);
        }

        Map<Long, Long> noteCountByCourse = new HashMap<>();
        for (Object[] row : noteRepository.countByCourseForStudent(student.getId())) {
            noteCountByCourse.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }

        Map<Long, Map<Long, QuizBest>> bestByCourseQuiz = new HashMap<>();
        for (Object[] row : quizSubmissionRepository.bestByQuizForStudent(student.getId())) {
            long courseId = ((Number) row[0]).longValue();
            long quizId = ((Number) row[1]).longValue();
            bestByCourseQuiz.computeIfAbsent(courseId, ignored -> new HashMap<>())
                    .put(quizId, new QuizBest(
                            ((Number) row[2]).longValue(),
                            toBigDecimal(row[3]),
                            (Instant) row[4]
                    ));
        }

        Set<Long> ownerIds = courses.values().stream()
                .map(Course::getOwnerId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, User> owners = userRepository.findAllById(ownerIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));

        List<StatisticsResponses.StudentCourseStat> courseStats = new ArrayList<>();
        double totalActiveSeconds = 0;
        int completedCourseCount = 0;
        double totalCoveredSeconds = 0;
        int totalCourseDurationSeconds = 0;
        for (Enrollment enrollment : enrollments) {
            Course course = courses.get(enrollment.getCourseId());
            if (course == null) {
                continue;
            }
            List<Video> courseVideos = videosByCourse.getOrDefault(course.getId(), List.of());
            int totalDuration = 0;
            for (Video video : courseVideos) {
                totalDuration += video.getDurationSeconds();
            }
            Map<Long, VideoProgress> progressForCourse =
                    progressByCourseVideo.getOrDefault(course.getId(), Map.of());
            double covered = 0;
            VideoProgress resumeProgress = null;
            for (Video video : courseVideos) {
                VideoProgress progress = progressForCourse.get(video.getId());
                if (progress == null) {
                    continue;
                }
                covered += cappedCovered(progress.getCoveredSeconds(), video.getDurationSeconds());
                if (resumeProgress == null
                        || compareProgressRecency(progress, resumeProgress) > 0) {
                    resumeProgress = progress;
                }
            }
            double active = activeByCourseVideo.getOrDefault(course.getId(), Map.of())
                    .values().stream().mapToDouble(Double::doubleValue).sum();
            double percent = percent(covered, totalDuration);
            boolean completed = completed(covered, totalDuration);

            StatisticsResponses.ResumeInfo resume = null;
            if (resumeProgress != null) {
                Video video = videoById.get(resumeProgress.getVideoId());
                if (video != null) {
                    resume = new StatisticsResponses.ResumeInfo(
                            video.getId(),
                            video.getChapterId(),
                            video.getTitle(),
                            resumeProgress.getLastPositionSeconds(),
                            resumeProgress.getUpdatedAt()
                    );
                }
            }

            List<Quiz> courseQuizzes = sortedQuizzes(
                    quizzesByCourse.getOrDefault(course.getId(), List.of()),
                    chapterById
            );
            Map<Long, QuizBest> bestForCourse =
                    bestByCourseQuiz.getOrDefault(course.getId(), Map.of());
            List<StatisticsResponses.QuizFeedback> quizFeedback = new ArrayList<>();
            for (Quiz quiz : courseQuizzes) {
                QuestionMeta meta = questionMeta.getOrDefault(quiz.getId(), new QuestionMeta(0, BigDecimal.ZERO));
                QuizBest best = bestForCourse.get(quiz.getId());
                Chapter chapter = chapterById.get(quiz.getChapterId());
                BigDecimal bestScore = best == null ? null : best.bestScore();
                Double bestPercent = bestScore == null ? null : percentOfScore(bestScore, meta.maxScore());
                quizFeedback.add(new StatisticsResponses.QuizFeedback(
                        quiz.getId(),
                        quiz.getChapterId(),
                        chapter == null ? null : chapter.getTitle(),
                        meta.maxScore(),
                        best == null ? 0 : best.submissionCount(),
                        bestScore,
                        bestPercent,
                        best == null ? null : best.lastSubmittedAt()
                ));
            }

            long noteCount = noteCountByCourse.getOrDefault(course.getId(), 0L);
            User teacher = owners.get(course.getOwnerId());
            courseStats.add(new StatisticsResponses.StudentCourseStat(
                    course.getId(),
                    course.getCourseName(),
                    teacher == null ? null : teacher.getDisplayName(),
                    course.getStatus(),
                    course.getStatus() == CourseStatus.PUBLISHED,
                    enrollment.getJoinedAt(),
                    chaptersByCourse.getOrDefault(course.getId(), List.of()).size(),
                    courseVideos.size(),
                    totalDuration,
                    round2(covered),
                    percent,
                    completed,
                    round2(active),
                    resume,
                    quizFeedback,
                    noteCount
            ));
            totalActiveSeconds += active;
            totalCoveredSeconds += covered;
            totalCourseDurationSeconds += totalDuration;
            if (completed) {
                completedCourseCount += 1;
            }
        }

        return new StatisticsResponses.StudentOverview(
                student.getId(),
                student.getUsername(),
                student.getDisplayName(),
                round2(totalActiveSeconds),
                courseStats.size(),
                completedCourseCount,
                round2(totalCoveredSeconds),
                totalCourseDurationSeconds,
                courseStats
        );
    }

    // ---------------------------------------------------------------------
    // Teacher course statistics
    // ---------------------------------------------------------------------

    @Transactional(readOnly = true)
    public StatisticsResponses.TeacherCourseStatistics courseStatistics(
            String username,
            Long courseId,
            String fromRaw,
            String toRaw
    ) {
        User teacher = currentUser(username);
        Course course = ownedCourse(teacher, courseId);
        Instant from = parseInstant(fromRaw, "from");
        Instant to = parseInstant(toRaw, "to");
        validateRange(from, to);

        List<Chapter> chapters = chapterRepository.findByCourseIdOrderBySortOrderAscIdAsc(courseId);
        Map<Long, Chapter> chapterById = chapters.stream()
                .collect(Collectors.toMap(Chapter::getId, Function.identity()));
        List<Long> chapterIds = chapters.stream().map(Chapter::getId).toList();
        List<Video> videos = chapterIds.isEmpty()
                ? List.of()
                : videoRepository.findByChapterIdInOrderByChapterIdAscSortOrderAscIdAsc(chapterIds);
        Map<Long, List<Video>> videosByChapter = videos.stream()
                .collect(Collectors.groupingBy(Video::getChapterId));
        Map<Long, Video> videoById = videos.stream()
                .collect(Collectors.toMap(Video::getId, Function.identity()));
        Map<Long, Long> videoToChapter = new HashMap<>();
        for (Video video : videos) {
            videoToChapter.put(video.getId(), video.getChapterId());
        }
        int totalCourseDuration = videos.stream().mapToInt(Video::getDurationSeconds).sum();

        List<Quiz> quizzes = sortedQuizzes(quizRepository.findByCourseId(courseId), chapterById);
        Set<Long> quizIds = quizzes.stream().map(Quiz::getId).collect(Collectors.toSet());
        Map<Long, QuestionMeta> questionMeta = loadQuestionMeta(quizIds);

        List<Enrollment> enrollments =
                enrollmentRepository.findByCourseIdOrderByJoinedAtAscIdAsc(courseId);
        Set<Long> enrolledIds = enrollments.stream()
                .map(Enrollment::getStudentId)
                .collect(Collectors.toCollection(HashSet::new));
        int enrolledCount = enrollments.size();

        Map<Long, Map<Long, VideoProgress>> progressByStudentVideo = new HashMap<>();
        for (VideoProgress progress : videoProgressRepository.findByCourseId(courseId)) {
            if (!enrolledIds.isEmpty() && !enrolledIds.contains(progress.getStudentId())) {
                continue;
            }
            progressByStudentVideo
                    .computeIfAbsent(progress.getStudentId(), ignored -> new HashMap<>())
                    .put(progress.getVideoId(), progress);
        }

        Map<Long, Map<Long, Double>> activeByStudentVideo = new HashMap<>();
        for (Object[] row : progressEventRepository.sumActiveByStudentVideoForCourse(
                courseId, from, to)) {
            long studentId = ((Number) row[0]).longValue();
            long videoId = ((Number) row[1]).longValue();
            double seconds = ((Number) row[2]).doubleValue();
            if (!enrolledIds.isEmpty() && !enrolledIds.contains(studentId)) {
                continue;
            }
            activeByStudentVideo
                    .computeIfAbsent(studentId, ignored -> new HashMap<>())
                    .merge(videoId, seconds, Double::sum);
        }

        Map<Long, Long> noteCountByStudent = new HashMap<>();
        for (Object[] row : noteRepository.countByStudentForCourse(courseId, from, to)) {
            long studentId = ((Number) row[0]).longValue();
            if (enrolledIds.isEmpty() || enrolledIds.contains(studentId)) {
                noteCountByStudent.put(studentId, ((Number) row[1]).longValue());
            }
        }

        Map<Long, Map<Long, QuizBest>> bestByQuizStudent = new HashMap<>();
        for (Object[] row : quizSubmissionRepository.bestByQuizStudentForCourse(
                courseId, from, to)) {
            long quizId = ((Number) row[0]).longValue();
            long studentId = ((Number) row[1]).longValue();
            if (!quizIds.contains(quizId) || (!enrolledIds.isEmpty() && !enrolledIds.contains(studentId))) {
                continue;
            }
            bestByQuizStudent
                    .computeIfAbsent(quizId, ignored -> new HashMap<>())
                    .put(studentId, new QuizBest(
                            ((Number) row[2]).longValue(),
                            toBigDecimal(row[3]),
                            (Instant) row[4]
                    ));
        }

        Map<Long, Double> percentByStudent = new HashMap<>();
        Map<Long, Double> activeByStudent = new HashMap<>();
        double totalActiveSeconds = 0;
        int completedStudentCount = 0;
        int bucket0 = 0;
        int bucket1 = 0;
        int bucket2 = 0;
        for (Long studentId : enrolledIds) {
            Map<Long, VideoProgress> progressMap =
                    progressByStudentVideo.getOrDefault(studentId, Map.of());
            double covered = coveredForVideos(progressMap, videos.stream().map(Video::getId).toList(), videoById);
            double studentPercent = percent(covered, totalCourseDuration);
            percentByStudent.put(studentId, studentPercent);
            if (completed(covered, totalCourseDuration)) {
                completedStudentCount += 1;
            }
            if (studentPercent < 60.0) {
                bucket0 += 1;
            } else if (studentPercent < 90.0) {
                bucket1 += 1;
            } else {
                bucket2 += 1;
            }
            double active = activeByStudentVideo.getOrDefault(studentId, Map.of())
                    .values().stream().mapToDouble(Double::doubleValue).sum();
            activeByStudent.put(studentId, active);
            totalActiveSeconds += active;
        }

        Double averageProgressPercent = null;
        Double completedRatePercent = null;
        Double averageActiveSeconds = null;
        if (enrolledCount > 0) {
            double sumPercent = percentByStudent.values().stream().mapToDouble(Double::doubleValue).sum();
            averageProgressPercent = round2(sumPercent / enrolledCount);
            completedRatePercent = round2(completedStudentCount * 100.0 / enrolledCount);
            averageActiveSeconds = round2(totalActiveSeconds / enrolledCount);
        }

        List<StatisticsResponses.DistributionBucket> distribution = List.of(
                new StatisticsResponses.DistributionBucket(
                        "0–60%", 0, 60.0, bucket0, rate(bucket0, enrolledCount)),
                new StatisticsResponses.DistributionBucket(
                        "60–90%", 60.0, 90.0, bucket1, rate(bucket1, enrolledCount)),
                new StatisticsResponses.DistributionBucket(
                        "90–100%", 90.0, null, bucket2, rate(bucket2, enrolledCount))
        );

        List<StatisticsResponses.ChapterStat> chapterStats = new ArrayList<>();
        for (Chapter chapter : chapters) {
            List<Video> chapterVideos = videosByChapter.getOrDefault(chapter.getId(), List.of());
            int chapterDuration = chapterVideos.stream().mapToInt(Video::getDurationSeconds).sum();
            List<Long> chapterVideoIds = chapterVideos.stream().map(Video::getId).toList();
            int chapterCompleted = 0;
            double chapterPercentSum = 0;
            for (Long studentId : enrolledIds) {
                Map<Long, VideoProgress> progressMap =
                        progressByStudentVideo.getOrDefault(studentId, Map.of());
                double covered = coveredForVideos(progressMap, chapterVideoIds, videoById);
                double chapterPercent = percent(covered, chapterDuration);
                chapterPercentSum += chapterPercent;
                if (completed(covered, chapterDuration)) {
                    chapterCompleted += 1;
                }
            }
            double chapterActive = 0;
            for (Long studentId : enrolledIds) {
                Map<Long, Double> activeMap = activeByStudentVideo.getOrDefault(studentId, Map.of());
                for (Long videoId : chapterVideoIds) {
                    chapterActive += activeMap.getOrDefault(videoId, 0.0);
                }
            }
            chapterStats.add(new StatisticsResponses.ChapterStat(
                    chapter.getId(),
                    chapter.getTitle(),
                    chapter.getSortOrder(),
                    chapterVideos.size(),
                    chapterDuration,
                    enrolledCount > 0 ? round2(chapterPercentSum / enrolledCount) : null,
                    chapterCompleted,
                    round2(chapterActive)
            ));
        }

        List<StatisticsResponses.QuizStat> quizStats = new ArrayList<>();
        long quizSubmissionCount = 0;
        Set<Long> quizSubmitters = new HashSet<>();
        double quizPercentSum = 0;
        long quizPercentPairs = 0;
        for (Quiz quiz : quizzes) {
            QuestionMeta meta = questionMeta.getOrDefault(
                    quiz.getId(),
                    new QuestionMeta(0, BigDecimal.ZERO)
            );
            Map<Long, QuizBest> bestMap = bestByQuizStudent.getOrDefault(quiz.getId(), Map.of());
            int submittedCount = bestMap.size();
            long submissionCount = bestMap.values().stream().mapToLong(QuizBest::submissionCount).sum();
            Double averageScore = null;
            Double averagePercent = null;
            if (submittedCount > 0) {
                double sumBest = 0;
                double sumPercent = 0;
                for (QuizBest best : bestMap.values()) {
                    sumBest += best.bestScore().doubleValue();
                    sumPercent += percentOfScore(best.bestScore(), meta.maxScore());
                }
                averageScore = round2(sumBest / submittedCount);
                averagePercent = round2(sumPercent / submittedCount);
            }
            quizSubmissionCount += submissionCount;
            if (submittedCount > 0) {
                quizSubmitters.addAll(bestMap.keySet());
                for (QuizBest best : bestMap.values()) {
                    quizPercentSum += percentOfScore(best.bestScore(), meta.maxScore());
                    quizPercentPairs += 1;
                }
            }
            Chapter chapter = chapterById.get(quiz.getChapterId());
            quizStats.add(new StatisticsResponses.QuizStat(
                    quiz.getId(),
                    quiz.getChapterId(),
                    chapter == null ? null : chapter.getTitle(),
                    meta.questionCount(),
                    meta.maxScore(),
                    averageScore,
                    averagePercent,
                    submittedCount,
                    enrolledCount,
                    submissionCount
            ));
        }

        Double averageQuizPercent = quizPercentPairs > 0
                ? round2(quizPercentSum / quizPercentPairs)
                : null;
        Integer quizSubmitterCount = quizSubmitters.isEmpty() ? null : quizSubmitters.size();
        long noteCount = noteRepository.countForCourseRange(courseId, from, to);

        return new StatisticsResponses.TeacherCourseStatistics(
                course.getId(),
                course.getCourseName(),
                from,
                to,
                enrolledCount,
                averageProgressPercent,
                completedStudentCount,
                completedRatePercent,
                averageActiveSeconds,
                round2(totalActiveSeconds),
                noteCount,
                quizSubmissionCount,
                quizSubmitterCount,
                averageQuizPercent,
                distribution,
                chapterStats,
                quizStats
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<StatisticsResponses.TeacherStudentRow> courseStudents(
            String username,
            Long courseId,
            String fromRaw,
            String toRaw,
            String keyword,
            int page,
            int size
    ) {
        User teacher = currentUser(username);
        ownedCourse(teacher, courseId);
        Instant from = parseInstant(fromRaw, "from");
        Instant to = parseInstant(toRaw, "to");
        validateRange(from, to);
        if (page < 0 || size < 1 || size > 100) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "page must be >= 0 and size must be between 1 and 100"
            );
        }
        String pattern = keywordPattern(keyword);
        Page<Enrollment> found = enrollmentRepository.searchStudentsForCourse(
                courseId,
                pattern,
                PageRequest.of(page, size)
        );
        if (found.getContent().isEmpty()) {
            return PageResponse.of(
                    List.of(),
                    found.getNumber(),
                    found.getSize(),
                    found.getTotalElements(),
                    found.getTotalPages()
            );
        }
        List<StatisticsResponses.TeacherStudentRow> rows = buildStudentRows(
                courseId,
                found.getContent(),
                from,
                to
        );
        return PageResponse.of(
                rows,
                found.getNumber(),
                found.getSize(),
                found.getTotalElements(),
                found.getTotalPages()
        );
    }

    @Transactional
    public StudentCsvExporter.CsvExportDocument exportStudentsCsv(
            String username,
            Long courseId,
            String fromRaw,
            String toRaw,
            String keyword
    ) {
        User teacher = currentUser(username);
        ownedCourse(teacher, courseId);
        Instant from = parseInstant(fromRaw, "from");
        Instant to = parseInstant(toRaw, "to");
        validateRange(from, to);
        String pattern = keywordPattern(keyword);
        long matching = enrollmentRepository.countStudentsForCourse(courseId, pattern);
        StudentCsvExporter.validateRowCount(matching);
        List<Enrollment> enrollments =
                enrollmentRepository.searchAllStudentsForCourse(courseId, pattern);
        List<StatisticsResponses.TeacherStudentRow> rows =
                buildStudentRows(courseId, enrollments, from, to);
        StudentCsvExporter.CsvExportDocument document =
                StudentCsvExporter.export(courseId, rows, Instant.now());
        auditService.record(
                teacher.getId(),
                AuditAction.EXPORT_CSV,
                AuditService.TARGET_COURSE,
                courseId,
                null,
                "CSV",
                exportAuditReason(from, to, pattern != null, document.rowCount())
        );
        return document;
    }

    private String exportAuditReason(
            Instant from,
            Instant to,
            boolean keywordFiltered,
            int rowCount
    ) {
        String reason = "rows=" + rowCount
                + "; from=" + (from == null ? "any" : from)
                + "; to=" + (to == null ? "any" : to)
                + "; keywordFiltered=" + keywordFiltered;
        return reason.length() <= 500 ? reason : reason.substring(0, 500);
    }

    private List<StatisticsResponses.TeacherStudentRow> buildStudentRows(
            Long courseId,
            List<Enrollment> enrollments,
            Instant from,
            Instant to
    ) {
        if (enrollments.isEmpty()) {
            return List.of();
        }
        List<Long> studentIds = enrollments.stream()
                .map(Enrollment::getStudentId)
                .toList();
        Map<Long, User> users = userRepository.findAllById(studentIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));

        List<Chapter> chapters = chapterRepository.findByCourseIdOrderBySortOrderAscIdAsc(courseId);
        Map<Long, Chapter> chapterById = chapters.stream()
                .collect(Collectors.toMap(Chapter::getId, Function.identity()));
        List<Long> chapterIds = chapters.stream().map(Chapter::getId).toList();
        List<Video> videos = chapterIds.isEmpty()
                ? List.of()
                : videoRepository.findByChapterIdInOrderByChapterIdAscSortOrderAscIdAsc(chapterIds);
        List<Quiz> quizzes = sortedQuizzes(quizRepository.findByCourseId(courseId), chapterById);
        Set<Long> quizIds = quizzes.stream().map(Quiz::getId).collect(Collectors.toSet());
        Map<Long, QuestionMeta> questionMeta = loadQuestionMeta(quizIds);

        Map<Long, Map<Long, VideoProgress>> progressByStudent = new HashMap<>();
        for (VideoProgress progress : videoProgressRepository.findByCourseIdAndStudentIdIn(
                courseId, studentIds)) {
            progressByStudent
                    .computeIfAbsent(progress.getStudentId(), ignored -> new HashMap<>())
                    .put(progress.getVideoId(), progress);
        }
        Map<Long, Map<Long, Double>> activeByStudent = new HashMap<>();
        for (Object[] row : progressEventRepository.sumActiveByStudentVideoForCourseStudents(
                courseId, studentIds, from, to)) {
            long studentId = ((Number) row[0]).longValue();
            long videoId = ((Number) row[1]).longValue();
            double seconds = ((Number) row[2]).doubleValue();
            activeByStudent
                    .computeIfAbsent(studentId, ignored -> new HashMap<>())
                    .merge(videoId, seconds, Double::sum);
        }
        Map<Long, Long> noteCounts = new HashMap<>();
        for (Object[] row : noteRepository.countByStudentForCourseStudents(
                courseId, studentIds, from, to)) {
            noteCounts.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }
        Map<Long, Map<Long, QuizBest>> bestByStudentQuiz = new HashMap<>();
        for (Object[] row : quizSubmissionRepository.bestByQuizStudentForCourseStudents(
                courseId, studentIds, from, to)) {
            long quizId = ((Number) row[0]).longValue();
            long studentId = ((Number) row[1]).longValue();
            if (!quizIds.contains(quizId)) {
                continue;
            }
            bestByStudentQuiz
                    .computeIfAbsent(studentId, ignored -> new HashMap<>())
                    .put(quizId, new QuizBest(
                            ((Number) row[2]).longValue(),
                            toBigDecimal(row[3]),
                            (Instant) row[4]
                    ));
        }

        int totalDuration = videos.stream().mapToInt(Video::getDurationSeconds).sum();
        List<StatisticsResponses.TeacherStudentRow> rows = new ArrayList<>();
        for (Enrollment enrollment : enrollments) {
            Long studentId = enrollment.getStudentId();
            User user = users.get(studentId);
            Map<Long, VideoProgress> progressMap =
                    progressByStudent.getOrDefault(studentId, Map.of());
            Map<Long, Double> activeMap = activeByStudent.getOrDefault(studentId, Map.of());
            List<StatisticsResponses.StudentVideoProgress> videoRows = new ArrayList<>();
            double coveredTotal = 0;
            double activeTotal = 0;
            for (Video video : videos) {
                VideoProgress progress = progressMap.get(video.getId());
                double covered = progress == null
                        ? 0
                        : cappedCovered(progress.getCoveredSeconds(), video.getDurationSeconds());
                double active = activeMap.getOrDefault(video.getId(), 0.0);
                coveredTotal += covered;
                activeTotal += active;
                videoRows.add(new StatisticsResponses.StudentVideoProgress(
                        video.getId(),
                        video.getChapterId(),
                        video.getTitle(),
                        video.getDurationSeconds(),
                        round2(covered),
                        percent(covered, video.getDurationSeconds()),
                        completed(covered, video.getDurationSeconds()),
                        round2(active)
                ));
            }
            List<StatisticsResponses.StudentQuizBest> quizRows = new ArrayList<>();
            Map<Long, QuizBest> bestMap = bestByStudentQuiz.getOrDefault(studentId, Map.of());
            for (Quiz quiz : quizzes) {
                QuestionMeta meta = questionMeta.getOrDefault(
                        quiz.getId(),
                        new QuestionMeta(0, BigDecimal.ZERO)
                );
                QuizBest best = bestMap.get(quiz.getId());
                Chapter chapter = chapterById.get(quiz.getChapterId());
                quizRows.add(new StatisticsResponses.StudentQuizBest(
                        quiz.getId(),
                        chapter == null ? null : chapter.getTitle(),
                        best == null ? null : best.bestScore(),
                        meta.maxScore(),
                        best == null ? null : percentOfScore(best.bestScore(), meta.maxScore()),
                        best == null ? 0 : best.submissionCount()
                ));
            }
            rows.add(new StatisticsResponses.TeacherStudentRow(
                    studentId,
                    user == null ? null : user.getUsername(),
                    user == null ? null : user.getDisplayName(),
                    enrollment.getJoinedAt(),
                    videos.size(),
                    totalDuration,
                    round2(coveredTotal),
                    percent(coveredTotal, totalDuration),
                    completed(coveredTotal, totalDuration),
                    round2(activeTotal),
                    noteCounts.getOrDefault(studentId, 0L),
                    quizRows,
                    videoRows
            ));
        }
        return rows;
    }

    // ---------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------

    private record QuestionMeta(int questionCount, BigDecimal maxScore) {
    }

    private record QuizBest(long submissionCount, BigDecimal bestScore, Instant lastSubmittedAt) {
    }

    private User currentUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "User not found"));
    }

    private Course ownedCourse(User teacher, Long courseId) {
        if (courseId == null || courseId <= 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "courseId: must be positive");
        }
        return courseRepository.findByIdAndOwnerId(courseId, teacher.getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
    }

    private Map<Long, QuestionMeta> loadQuestionMeta(Collection<Long> quizIds) {
        if (quizIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, QuestionMeta> result = new HashMap<>();
        for (Object[] row : questionRepository.countAndSumScoreByQuizIds(quizIds)) {
            long quizId = ((Number) row[0]).longValue();
            int count = ((Number) row[1]).intValue();
            BigDecimal sum = toBigDecimal(row[2]).setScale(2, RoundingMode.HALF_UP);
            result.put(quizId, new QuestionMeta(count, sum));
        }
        return result;
    }

    private List<Quiz> sortedQuizzes(List<Quiz> quizzes, Map<Long, Chapter> chapterById) {
        return quizzes.stream()
                .sorted(Comparator
                        .comparingInt((Quiz quiz) -> {
                            Chapter chapter = chapterById.get(quiz.getChapterId());
                            return chapter == null ? Integer.MAX_VALUE : chapter.getSortOrder();
                        })
                        .thenComparing(Quiz::getId))
                .toList();
    }

    private double coveredForVideos(
            Map<Long, VideoProgress> progressByVideo,
            List<Long> videoIds,
            Map<Long, Video> videoById
    ) {
        double covered = 0;
        for (Long videoId : videoIds) {
            Video video = videoById.get(videoId);
            VideoProgress progress = progressByVideo.get(videoId);
            if (video != null && progress != null) {
                covered += cappedCovered(progress.getCoveredSeconds(), video.getDurationSeconds());
            }
        }
        return covered;
    }

    private double cappedCovered(double coveredSeconds, int durationSeconds) {
        if (durationSeconds <= 0) {
            return 0;
        }
        return Math.max(0, Math.min(coveredSeconds, durationSeconds));
    }

    private int compareProgressRecency(VideoProgress left, VideoProgress right) {
        int byTime = compareInstants(left.getUpdatedAt(), right.getUpdatedAt());
        if (byTime != 0) {
            return byTime;
        }
        return Long.compare(left.getVideoId(), right.getVideoId());
    }

    private int compareInstants(Instant left, Instant right) {
        if (left == null && right == null) {
            return 0;
        }
        if (left == null) {
            return -1;
        }
        if (right == null) {
            return 1;
        }
        return left.compareTo(right);
    }

    private double percent(double coveredSeconds, int totalDurationSeconds) {
        if (totalDurationSeconds <= 0) {
            return 0;
        }
        return round2(coveredSeconds * 100.0 / totalDurationSeconds);
    }

    private boolean completed(double coveredSeconds, int totalDurationSeconds) {
        return totalDurationSeconds > 0
                && coveredSeconds > 0
                && coveredSeconds * 100.0 / totalDurationSeconds >= COMPLETION_THRESHOLD_PERCENT;
    }

    private double percentOfScore(BigDecimal score, BigDecimal maxScore) {
        if (score == null || maxScore == null || maxScore.signum() <= 0) {
            return 0;
        }
        return round2(score.doubleValue() * 100.0 / maxScore.doubleValue());
    }

    private double rate(int count, int total) {
        return total > 0 ? round2(count * 100.0 / total) : 0.0;
    }

    private double round2(double value) {
        if (!Double.isFinite(value)) {
            return 0;
        }
        return Math.round(value * 100.0) / 100.0;
    }

    private BigDecimal toBigDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        return BigDecimal.valueOf(((Number) value).doubleValue());
    }

    private Instant parseInstant(String raw, String field) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Instant.parse(raw.trim());
        } catch (DateTimeParseException exception) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    field + ": must be an ISO-8601 UTC instant"
            );
        }
    }

    private void validateRange(Instant from, Instant to) {
        if (from != null && to != null && !from.isBefore(to)) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "from must be earlier than to"
            );
        }
    }

    private String keywordPattern(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > MAX_KEYWORD_LENGTH) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "keyword: must be at most 100 characters"
            );
        }
        String escaped = trimmed.toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
        return "%" + escaped + "%";
    }

}
