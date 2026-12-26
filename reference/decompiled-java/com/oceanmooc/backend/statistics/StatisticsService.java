package com.oceanmooc.backend.statistics;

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
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.Generated;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StatisticsService {
   private static final double COMPLETION_THRESHOLD_PERCENT = (double)90.0F;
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

   @Transactional(
      readOnly = true
   )
   public StatisticsResponses.StudentOverview studentOverview(String username) {
      User student = this.currentUser(username);
      List<Enrollment> enrollments = this.enrollmentRepository.findByStudentIdOrderByJoinedAtAscIdAsc(student.getId());
      if (enrollments.isEmpty()) {
         return new StatisticsResponses.StudentOverview(student.getId(), student.getUsername(), student.getDisplayName(), (double)0.0F, 0, 0, (double)0.0F, 0, List.of());
      } else {
         List<Long> courseIds = enrollments.stream().map(Enrollment::getCourseId).distinct().toList();
         Map<Long, Course> courses = (Map)this.courseRepository.findAllById(courseIds).stream().collect(Collectors.toMap(Course::getId, Function.identity()));
         Stream var10000 = courseIds.stream();
         Objects.requireNonNull(courses);
         List<Long> existingCourseIds = var10000.filter(courses::containsKey).toList();
         if (existingCourseIds.isEmpty()) {
            return new StatisticsResponses.StudentOverview(student.getId(), student.getUsername(), student.getDisplayName(), (double)0.0F, 0, 0, (double)0.0F, 0, List.of());
         } else {
            List<Chapter> chapters = this.chapterRepository.findByCourseIdInOrderByCourseIdAscSortOrderAscIdAsc(existingCourseIds);
            Map<Long, List<Chapter>> chaptersByCourse = (Map)chapters.stream().collect(Collectors.groupingBy(Chapter::getCourseId));
            Map<Long, List<Long>> chapterIdsByCourse = new HashMap();

            for(Chapter chapter : chapters) {
               ((List)chapterIdsByCourse.computeIfAbsent(chapter.getCourseId(), (ignored) -> new ArrayList())).add(chapter.getId());
            }

            Map<Long, Chapter> chapterById = (Map)chapters.stream().collect(Collectors.toMap(Chapter::getId, Function.identity()));
            List<Long> chapterIds = chapters.stream().map(Chapter::getId).toList();
            List<Video> videos = chapterIds.isEmpty() ? List.of() : this.videoRepository.findByChapterIdInOrderByChapterIdAscSortOrderAscIdAsc(chapterIds);
            Map<Long, List<Video>> videosByChapter = (Map)videos.stream().collect(Collectors.groupingBy(Video::getChapterId));
            Map<Long, Video> videoById = (Map)videos.stream().collect(Collectors.toMap(Video::getId, Function.identity()));
            Map<Long, Long> videoToCourse = new HashMap();

            for(Chapter chapter : chapters) {
               for(Video video : (List)videosByChapter.getOrDefault(chapter.getId(), List.of())) {
                  videoToCourse.put(video.getId(), chapter.getCourseId());
               }
            }

            Map<Long, List<Video>> videosByCourse = new HashMap();

            for(Video video : videos) {
               Long courseId = (Long)videoToCourse.get(video.getId());
               if (courseId != null) {
                  ((List)videosByCourse.computeIfAbsent(courseId, (ignored) -> new ArrayList())).add(video);
               }
            }

            List<Quiz> quizzes = this.quizRepository.findByCourseIdIn(existingCourseIds);
            Map<Long, List<Quiz>> quizzesByCourse = (Map)quizzes.stream().collect(Collectors.groupingBy(Quiz::getCourseId));
            Map<Long, QuestionMeta> questionMeta = this.loadQuestionMeta(quizzes.stream().map(Quiz::getId).toList());
            List<VideoProgress> progressRows = this.videoProgressRepository.findByStudentId(student.getId());
            Map<Long, Map<Long, VideoProgress>> progressByCourseVideo = new HashMap();

            for(VideoProgress progress : progressRows) {
               Long courseId = (Long)videoToCourse.get(progress.getVideoId());
               if (courseId != null) {
                  ((Map)progressByCourseVideo.computeIfAbsent(courseId, (ignored) -> new HashMap())).put(progress.getVideoId(), progress);
               }
            }

            Map<Long, Map<Long, Double>> activeByCourseVideo = new HashMap();

            for(Object[] row : this.progressEventRepository.sumActiveByCourseVideoForStudent(student.getId())) {
               long courseId = ((Number)row[0]).longValue();
               long videoId = ((Number)row[1]).longValue();
               double seconds = ((Number)row[2]).doubleValue();
               ((Map)activeByCourseVideo.computeIfAbsent(courseId, (ignored) -> new HashMap())).merge(videoId, seconds, Double::sum);
            }

            Map<Long, Long> noteCountByCourse = new HashMap();

            for(Object[] row : this.noteRepository.countByCourseForStudent(student.getId())) {
               noteCountByCourse.put(((Number)row[0]).longValue(), ((Number)row[1]).longValue());
            }

            Map<Long, Map<Long, QuizBest>> bestByCourseQuiz = new HashMap();

            for(Object[] row : this.quizSubmissionRepository.bestByQuizForStudent(student.getId())) {
               long courseId = ((Number)row[0]).longValue();
               long quizId = ((Number)row[1]).longValue();
               ((Map)bestByCourseQuiz.computeIfAbsent(courseId, (ignored) -> new HashMap())).put(quizId, new QuizBest(((Number)row[2]).longValue(), this.toBigDecimal(row[3]), (Instant)row[4]));
            }

            Set<Long> ownerIds = (Set)courses.values().stream().map(Course::getOwnerId).filter(Objects::nonNull).collect(Collectors.toSet());
            Map<Long, User> owners = (Map)this.userRepository.findAllById(ownerIds).stream().collect(Collectors.toMap(User::getId, Function.identity()));
            List<StatisticsResponses.StudentCourseStat> courseStats = new ArrayList();
            double totalActiveSeconds = (double)0.0F;
            int completedCourseCount = 0;
            double totalCoveredSeconds = (double)0.0F;
            int totalCourseDurationSeconds = 0;

            for(Enrollment enrollment : enrollments) {
               Course course = (Course)courses.get(enrollment.getCourseId());
               if (course != null) {
                  List<Video> courseVideos = (List)videosByCourse.getOrDefault(course.getId(), List.of());
                  int totalDuration = 0;

                  for(Video video : courseVideos) {
                     totalDuration += video.getDurationSeconds();
                  }

                  Map<Long, VideoProgress> progressForCourse = (Map)progressByCourseVideo.getOrDefault(course.getId(), Map.of());
                  double covered = (double)0.0F;
                  VideoProgress resumeProgress = null;

                  for(Video video : courseVideos) {
                     VideoProgress progress = (VideoProgress)progressForCourse.get(video.getId());
                     if (progress != null) {
                        covered += this.cappedCovered(progress.getCoveredSeconds(), video.getDurationSeconds());
                        if (resumeProgress == null || this.compareProgressRecency(progress, resumeProgress) > 0) {
                           resumeProgress = progress;
                        }
                     }
                  }

                  double active = ((Map)activeByCourseVideo.getOrDefault(course.getId(), Map.of())).values().stream().mapToDouble(Double::doubleValue).sum();
                  double percent = this.percent(covered, totalDuration);
                  boolean completed = this.completed(covered, totalDuration);
                  StatisticsResponses.ResumeInfo resume = null;
                  if (resumeProgress != null) {
                     Video video = (Video)videoById.get(resumeProgress.getVideoId());
                     if (video != null) {
                        resume = new StatisticsResponses.ResumeInfo(video.getId(), video.getChapterId(), video.getTitle(), resumeProgress.getLastPositionSeconds(), resumeProgress.getUpdatedAt());
                     }
                  }

                  List<Quiz> courseQuizzes = this.sortedQuizzes((List)quizzesByCourse.getOrDefault(course.getId(), List.of()), chapterById);
                  Map<Long, QuizBest> bestForCourse = (Map)bestByCourseQuiz.getOrDefault(course.getId(), Map.of());
                  List<StatisticsResponses.QuizFeedback> quizFeedback = new ArrayList();

                  for(Quiz quiz : courseQuizzes) {
                     QuestionMeta meta = (QuestionMeta)questionMeta.getOrDefault(quiz.getId(), new QuestionMeta(0, BigDecimal.ZERO));
                     QuizBest best = (QuizBest)bestForCourse.get(quiz.getId());
                     Chapter chapter = (Chapter)chapterById.get(quiz.getChapterId());
                     BigDecimal bestScore = best == null ? null : best.bestScore();
                     Double bestPercent = bestScore == null ? null : this.percentOfScore(bestScore, meta.maxScore());
                     quizFeedback.add(new StatisticsResponses.QuizFeedback(quiz.getId(), quiz.getChapterId(), chapter == null ? null : chapter.getTitle(), meta.maxScore(), best == null ? 0L : best.submissionCount(), bestScore, bestPercent, best == null ? null : best.lastSubmittedAt()));
                  }

                  long noteCount = (Long)noteCountByCourse.getOrDefault(course.getId(), 0L);
                  User teacher = (User)owners.get(course.getOwnerId());
                  courseStats.add(new StatisticsResponses.StudentCourseStat(course.getId(), course.getCourseName(), teacher == null ? null : teacher.getDisplayName(), course.getStatus(), course.getStatus() == CourseStatus.PUBLISHED, enrollment.getJoinedAt(), ((List)chaptersByCourse.getOrDefault(course.getId(), List.of())).size(), courseVideos.size(), totalDuration, this.round2(covered), percent, completed, this.round2(active), resume, quizFeedback, noteCount));
                  totalActiveSeconds += active;
                  totalCoveredSeconds += covered;
                  totalCourseDurationSeconds += totalDuration;
                  if (completed) {
                     ++completedCourseCount;
                  }
               }
            }

            return new StatisticsResponses.StudentOverview(student.getId(), student.getUsername(), student.getDisplayName(), this.round2(totalActiveSeconds), courseStats.size(), completedCourseCount, this.round2(totalCoveredSeconds), totalCourseDurationSeconds, courseStats);
         }
      }
   }

   @Transactional(
      readOnly = true
   )
   public StatisticsResponses.TeacherCourseStatistics courseStatistics(String username, Long courseId, String fromRaw, String toRaw) {
      User teacher = this.currentUser(username);
      Course course = this.ownedCourse(teacher, courseId);
      Instant from = this.parseInstant(fromRaw, "from");
      Instant to = this.parseInstant(toRaw, "to");
      this.validateRange(from, to);
      List<Chapter> chapters = this.chapterRepository.findByCourseIdOrderBySortOrderAscIdAsc(courseId);
      Map<Long, Chapter> chapterById = (Map)chapters.stream().collect(Collectors.toMap(Chapter::getId, Function.identity()));
      List<Long> chapterIds = chapters.stream().map(Chapter::getId).toList();
      List<Video> videos = chapterIds.isEmpty() ? List.of() : this.videoRepository.findByChapterIdInOrderByChapterIdAscSortOrderAscIdAsc(chapterIds);
      Map<Long, List<Video>> videosByChapter = (Map)videos.stream().collect(Collectors.groupingBy(Video::getChapterId));
      Map<Long, Video> videoById = (Map)videos.stream().collect(Collectors.toMap(Video::getId, Function.identity()));
      Map<Long, Long> videoToChapter = new HashMap();

      for(Video video : videos) {
         videoToChapter.put(video.getId(), video.getChapterId());
      }

      int totalCourseDuration = videos.stream().mapToInt(Video::getDurationSeconds).sum();
      List<Quiz> quizzes = this.sortedQuizzes(this.quizRepository.findByCourseId(courseId), chapterById);
      Set<Long> quizIds = (Set)quizzes.stream().map(Quiz::getId).collect(Collectors.toSet());
      Map<Long, QuestionMeta> questionMeta = this.loadQuestionMeta(quizIds);
      List<Enrollment> enrollments = this.enrollmentRepository.findByCourseIdOrderByJoinedAtAscIdAsc(courseId);
      Set<Long> enrolledIds = (Set)enrollments.stream().map(Enrollment::getStudentId).collect(Collectors.toCollection(HashSet::new));
      int enrolledCount = enrollments.size();
      Map<Long, Map<Long, VideoProgress>> progressByStudentVideo = new HashMap();

      for(VideoProgress progress : this.videoProgressRepository.findByCourseId(courseId)) {
         if (enrolledIds.isEmpty() || enrolledIds.contains(progress.getStudentId())) {
            ((Map)progressByStudentVideo.computeIfAbsent(progress.getStudentId(), (ignored) -> new HashMap())).put(progress.getVideoId(), progress);
         }
      }

      Map<Long, Map<Long, Double>> activeByStudentVideo = new HashMap();

      for(Object[] row : this.progressEventRepository.sumActiveByStudentVideoForCourse(courseId, from, to)) {
         long studentId = ((Number)row[0]).longValue();
         long videoId = ((Number)row[1]).longValue();
         double seconds = ((Number)row[2]).doubleValue();
         if (enrolledIds.isEmpty() || enrolledIds.contains(studentId)) {
            ((Map)activeByStudentVideo.computeIfAbsent(studentId, (ignored) -> new HashMap())).merge(videoId, seconds, Double::sum);
         }
      }

      Map<Long, Long> noteCountByStudent = new HashMap();

      for(Object[] row : this.noteRepository.countByStudentForCourse(courseId, from, to)) {
         long studentId = ((Number)row[0]).longValue();
         if (enrolledIds.isEmpty() || enrolledIds.contains(studentId)) {
            noteCountByStudent.put(studentId, ((Number)row[1]).longValue());
         }
      }

      Map<Long, Map<Long, QuizBest>> bestByQuizStudent = new HashMap();

      for(Object[] row : this.quizSubmissionRepository.bestByQuizStudentForCourse(courseId, from, to)) {
         long quizId = ((Number)row[0]).longValue();
         long studentId = ((Number)row[1]).longValue();
         if (quizIds.contains(quizId) && (enrolledIds.isEmpty() || enrolledIds.contains(studentId))) {
            ((Map)bestByQuizStudent.computeIfAbsent(quizId, (ignored) -> new HashMap())).put(studentId, new QuizBest(((Number)row[2]).longValue(), this.toBigDecimal(row[3]), (Instant)row[4]));
         }
      }

      Map<Long, Double> percentByStudent = new HashMap();
      Map<Long, Double> activeByStudent = new HashMap();
      double totalActiveSeconds = (double)0.0F;
      int completedStudentCount = 0;
      int bucket0 = 0;
      int bucket1 = 0;
      int bucket2 = 0;

      for(Long studentId : enrolledIds) {
         Map<Long, VideoProgress> progressMap = (Map)progressByStudentVideo.getOrDefault(studentId, Map.of());
         double covered = this.coveredForVideos(progressMap, videos.stream().map(Video::getId).toList(), videoById);
         double studentPercent = this.percent(covered, totalCourseDuration);
         percentByStudent.put(studentId, studentPercent);
         if (this.completed(covered, totalCourseDuration)) {
            ++completedStudentCount;
         }

         if (studentPercent < (double)60.0F) {
            ++bucket0;
         } else if (studentPercent < (double)90.0F) {
            ++bucket1;
         } else {
            ++bucket2;
         }

         double active = ((Map)activeByStudentVideo.getOrDefault(studentId, Map.of())).values().stream().mapToDouble(Double::doubleValue).sum();
         activeByStudent.put(studentId, active);
         totalActiveSeconds += active;
      }

      Double averageProgressPercent = null;
      Double completedRatePercent = null;
      Double averageActiveSeconds = null;
      if (enrolledCount > 0) {
         double sumPercent = percentByStudent.values().stream().mapToDouble(Double::doubleValue).sum();
         averageProgressPercent = this.round2(sumPercent / (double)enrolledCount);
         completedRatePercent = this.round2((double)completedStudentCount * (double)100.0F / (double)enrolledCount);
         averageActiveSeconds = this.round2(totalActiveSeconds / (double)enrolledCount);
      }

      List<StatisticsResponses.DistributionBucket> distribution = List.of(new StatisticsResponses.DistributionBucket("0–60%", (double)0.0F, (double)60.0F, bucket0, this.rate(bucket0, enrolledCount)), new StatisticsResponses.DistributionBucket("60–90%", (double)60.0F, (double)90.0F, bucket1, this.rate(bucket1, enrolledCount)), new StatisticsResponses.DistributionBucket("90–100%", (double)90.0F, (Double)null, bucket2, this.rate(bucket2, enrolledCount)));
      List<StatisticsResponses.ChapterStat> chapterStats = new ArrayList();

      for(Chapter chapter : chapters) {
         List<Video> chapterVideos = (List)videosByChapter.getOrDefault(chapter.getId(), List.of());
         int chapterDuration = chapterVideos.stream().mapToInt(Video::getDurationSeconds).sum();
         List<Long> chapterVideoIds = chapterVideos.stream().map(Video::getId).toList();
         int chapterCompleted = 0;
         double chapterPercentSum = (double)0.0F;

         for(Long studentId : enrolledIds) {
            Map<Long, VideoProgress> progressMap = (Map)progressByStudentVideo.getOrDefault(studentId, Map.of());
            double covered = this.coveredForVideos(progressMap, chapterVideoIds, videoById);
            double chapterPercent = this.percent(covered, chapterDuration);
            chapterPercentSum += chapterPercent;
            if (this.completed(covered, chapterDuration)) {
               ++chapterCompleted;
            }
         }

         double chapterActive = (double)0.0F;

         for(Long studentId : enrolledIds) {
            Map<Long, Double> activeMap = (Map)activeByStudentVideo.getOrDefault(studentId, Map.of());

            for(Long videoId : chapterVideoIds) {
               chapterActive += (Double)activeMap.getOrDefault(videoId, (double)0.0F);
            }
         }

         chapterStats.add(new StatisticsResponses.ChapterStat(chapter.getId(), chapter.getTitle(), chapter.getSortOrder(), chapterVideos.size(), chapterDuration, enrolledCount > 0 ? this.round2(chapterPercentSum / (double)enrolledCount) : null, chapterCompleted, this.round2(chapterActive)));
      }

      List<StatisticsResponses.QuizStat> quizStats = new ArrayList();
      long quizSubmissionCount = 0L;
      Set<Long> quizSubmitters = new HashSet();
      double quizPercentSum = (double)0.0F;
      long quizPercentPairs = 0L;

      for(Quiz quiz : quizzes) {
         QuestionMeta meta = (QuestionMeta)questionMeta.getOrDefault(quiz.getId(), new QuestionMeta(0, BigDecimal.ZERO));
         Map<Long, QuizBest> bestMap = (Map)bestByQuizStudent.getOrDefault(quiz.getId(), Map.of());
         int submittedCount = bestMap.size();
         long submissionCount = bestMap.values().stream().mapToLong(QuizBest::submissionCount).sum();
         Double averageScore = null;
         Double averagePercent = null;
         if (submittedCount > 0) {
            double sumBest = (double)0.0F;
            double sumPercent = (double)0.0F;

            for(QuizBest best : bestMap.values()) {
               sumBest += best.bestScore().doubleValue();
               sumPercent += this.percentOfScore(best.bestScore(), meta.maxScore());
            }

            averageScore = this.round2(sumBest / (double)submittedCount);
            averagePercent = this.round2(sumPercent / (double)submittedCount);
         }

         quizSubmissionCount += submissionCount;
         if (submittedCount > 0) {
            quizSubmitters.addAll(bestMap.keySet());

            for(QuizBest best : bestMap.values()) {
               quizPercentSum += this.percentOfScore(best.bestScore(), meta.maxScore());
               ++quizPercentPairs;
            }
         }

         Chapter chapter = (Chapter)chapterById.get(quiz.getChapterId());
         quizStats.add(new StatisticsResponses.QuizStat(quiz.getId(), quiz.getChapterId(), chapter == null ? null : chapter.getTitle(), meta.questionCount(), meta.maxScore(), averageScore, averagePercent, submittedCount, enrolledCount, submissionCount));
      }

      Double averageQuizPercent = quizPercentPairs > 0L ? this.round2(quizPercentSum / (double)quizPercentPairs) : null;
      Integer quizSubmitterCount = quizSubmitters.isEmpty() ? null : quizSubmitters.size();
      long noteCount = this.noteRepository.countForCourseRange(courseId, from, to);
      return new StatisticsResponses.TeacherCourseStatistics(course.getId(), course.getCourseName(), from, to, enrolledCount, averageProgressPercent, completedStudentCount, completedRatePercent, averageActiveSeconds, this.round2(totalActiveSeconds), noteCount, quizSubmissionCount, quizSubmitterCount, averageQuizPercent, distribution, chapterStats, quizStats);
   }

   @Transactional(
      readOnly = true
   )
   public PageResponse<StatisticsResponses.TeacherStudentRow> courseStudents(String username, Long courseId, String fromRaw, String toRaw, String keyword, int page, int size) {
      User teacher = this.currentUser(username);
      this.ownedCourse(teacher, courseId);
      Instant from = this.parseInstant(fromRaw, "from");
      Instant to = this.parseInstant(toRaw, "to");
      this.validateRange(from, to);
      if (page >= 0 && size >= 1 && size <= 100) {
         String pattern = this.keywordPattern(keyword);
         Page<Enrollment> found = this.enrollmentRepository.searchStudentsForCourse(courseId, pattern, PageRequest.of(page, size));
         if (found.getContent().isEmpty()) {
            return PageResponse.<StatisticsResponses.TeacherStudentRow>of(List.of(), found.getNumber(), found.getSize(), found.getTotalElements(), found.getTotalPages());
         } else {
            List<StatisticsResponses.TeacherStudentRow> rows = this.buildStudentRows(courseId, found.getContent(), from, to);
            return PageResponse.<StatisticsResponses.TeacherStudentRow>of(rows, found.getNumber(), found.getSize(), found.getTotalElements(), found.getTotalPages());
         }
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "page must be >= 0 and size must be between 1 and 100");
      }
   }

   @Transactional
   public StudentCsvExporter.CsvExportDocument exportStudentsCsv(String username, Long courseId, String fromRaw, String toRaw, String keyword) {
      User teacher = this.currentUser(username);
      this.ownedCourse(teacher, courseId);
      Instant from = this.parseInstant(fromRaw, "from");
      Instant to = this.parseInstant(toRaw, "to");
      this.validateRange(from, to);
      String pattern = this.keywordPattern(keyword);
      long matching = this.enrollmentRepository.countStudentsForCourse(courseId, pattern);
      StudentCsvExporter.validateRowCount(matching);
      List<Enrollment> enrollments = this.enrollmentRepository.searchAllStudentsForCourse(courseId, pattern);
      List<StatisticsResponses.TeacherStudentRow> rows = this.buildStudentRows(courseId, enrollments, from, to);
      StudentCsvExporter.CsvExportDocument document = StudentCsvExporter.export(courseId, rows, Instant.now());
      this.auditService.record(teacher.getId(), AuditAction.EXPORT_CSV, "COURSE", courseId, (String)null, "CSV", this.exportAuditReason(from, to, pattern != null, document.rowCount()));
      return document;
   }

   private String exportAuditReason(Instant from, Instant to, boolean keywordFiltered, int rowCount) {
      String reason = "rows=" + rowCount + "; from=" + String.valueOf(from == null ? "any" : from) + "; to=" + String.valueOf(to == null ? "any" : to) + "; keywordFiltered=" + keywordFiltered;
      return reason.length() <= 500 ? reason : reason.substring(0, 500);
   }

   private List<StatisticsResponses.TeacherStudentRow> buildStudentRows(Long courseId, List<Enrollment> enrollments, Instant from, Instant to) {
      if (enrollments.isEmpty()) {
         return List.of();
      } else {
         List<Long> studentIds = enrollments.stream().map(Enrollment::getStudentId).toList();
         Map<Long, User> users = (Map)this.userRepository.findAllById(studentIds).stream().collect(Collectors.toMap(User::getId, Function.identity()));
         List<Chapter> chapters = this.chapterRepository.findByCourseIdOrderBySortOrderAscIdAsc(courseId);
         Map<Long, Chapter> chapterById = (Map)chapters.stream().collect(Collectors.toMap(Chapter::getId, Function.identity()));
         List<Long> chapterIds = chapters.stream().map(Chapter::getId).toList();
         List<Video> videos = chapterIds.isEmpty() ? List.of() : this.videoRepository.findByChapterIdInOrderByChapterIdAscSortOrderAscIdAsc(chapterIds);
         List<Quiz> quizzes = this.sortedQuizzes(this.quizRepository.findByCourseId(courseId), chapterById);
         Set<Long> quizIds = (Set)quizzes.stream().map(Quiz::getId).collect(Collectors.toSet());
         Map<Long, QuestionMeta> questionMeta = this.loadQuestionMeta(quizIds);
         Map<Long, Map<Long, VideoProgress>> progressByStudent = new HashMap();

         for(VideoProgress progress : this.videoProgressRepository.findByCourseIdAndStudentIdIn(courseId, studentIds)) {
            ((Map)progressByStudent.computeIfAbsent(progress.getStudentId(), (ignored) -> new HashMap())).put(progress.getVideoId(), progress);
         }

         Map<Long, Map<Long, Double>> activeByStudent = new HashMap();

         for(Object[] row : this.progressEventRepository.sumActiveByStudentVideoForCourseStudents(courseId, studentIds, from, to)) {
            long studentId = ((Number)row[0]).longValue();
            long videoId = ((Number)row[1]).longValue();
            double seconds = ((Number)row[2]).doubleValue();
            ((Map)activeByStudent.computeIfAbsent(studentId, (ignored) -> new HashMap())).merge(videoId, seconds, Double::sum);
         }

         Map<Long, Long> noteCounts = new HashMap();

         for(Object[] row : this.noteRepository.countByStudentForCourseStudents(courseId, studentIds, from, to)) {
            noteCounts.put(((Number)row[0]).longValue(), ((Number)row[1]).longValue());
         }

         Map<Long, Map<Long, QuizBest>> bestByStudentQuiz = new HashMap();

         for(Object[] row : this.quizSubmissionRepository.bestByQuizStudentForCourseStudents(courseId, studentIds, from, to)) {
            long quizId = ((Number)row[0]).longValue();
            long studentId = ((Number)row[1]).longValue();
            if (quizIds.contains(quizId)) {
               ((Map)bestByStudentQuiz.computeIfAbsent(studentId, (ignored) -> new HashMap())).put(quizId, new QuizBest(((Number)row[2]).longValue(), this.toBigDecimal(row[3]), (Instant)row[4]));
            }
         }

         int totalDuration = videos.stream().mapToInt(Video::getDurationSeconds).sum();
         List<StatisticsResponses.TeacherStudentRow> rows = new ArrayList();

         for(Enrollment enrollment : enrollments) {
            Long studentId = enrollment.getStudentId();
            User user = (User)users.get(studentId);
            Map<Long, VideoProgress> progressMap = (Map)progressByStudent.getOrDefault(studentId, Map.of());
            Map<Long, Double> activeMap = (Map)activeByStudent.getOrDefault(studentId, Map.of());
            List<StatisticsResponses.StudentVideoProgress> videoRows = new ArrayList();
            double coveredTotal = (double)0.0F;
            double activeTotal = (double)0.0F;

            for(Video video : videos) {
               VideoProgress progress = (VideoProgress)progressMap.get(video.getId());
               double covered = progress == null ? (double)0.0F : this.cappedCovered(progress.getCoveredSeconds(), video.getDurationSeconds());
               double active = (Double)activeMap.getOrDefault(video.getId(), (double)0.0F);
               coveredTotal += covered;
               activeTotal += active;
               videoRows.add(new StatisticsResponses.StudentVideoProgress(video.getId(), video.getChapterId(), video.getTitle(), video.getDurationSeconds(), this.round2(covered), this.percent(covered, video.getDurationSeconds()), this.completed(covered, video.getDurationSeconds()), this.round2(active)));
            }

            List<StatisticsResponses.StudentQuizBest> quizRows = new ArrayList();
            Map<Long, QuizBest> bestMap = (Map)bestByStudentQuiz.getOrDefault(studentId, Map.of());

            for(Quiz quiz : quizzes) {
               QuestionMeta meta = (QuestionMeta)questionMeta.getOrDefault(quiz.getId(), new QuestionMeta(0, BigDecimal.ZERO));
               QuizBest best = (QuizBest)bestMap.get(quiz.getId());
               Chapter chapter = (Chapter)chapterById.get(quiz.getChapterId());
               quizRows.add(new StatisticsResponses.StudentQuizBest(quiz.getId(), chapter == null ? null : chapter.getTitle(), best == null ? null : best.bestScore(), meta.maxScore(), best == null ? null : this.percentOfScore(best.bestScore(), meta.maxScore()), best == null ? 0L : best.submissionCount()));
            }

            rows.add(new StatisticsResponses.TeacherStudentRow(studentId, user == null ? null : user.getUsername(), user == null ? null : user.getDisplayName(), enrollment.getJoinedAt(), videos.size(), totalDuration, this.round2(coveredTotal), this.percent(coveredTotal, totalDuration), this.completed(coveredTotal, totalDuration), this.round2(activeTotal), (Long)noteCounts.getOrDefault(studentId, 0L), quizRows, videoRows));
         }

         return rows;
      }
   }

   private User currentUser(String username) {
      return (User)this.userRepository.findByUsername(username).orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "User not found"));
   }

   private Course ownedCourse(User teacher, Long courseId) {
      if (courseId != null && courseId > 0L) {
         return (Course)this.courseRepository.findByIdAndOwnerId(courseId, teacher.getId()).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "courseId: must be positive");
      }
   }

   private Map<Long, QuestionMeta> loadQuestionMeta(Collection<Long> quizIds) {
      if (quizIds.isEmpty()) {
         return Map.of();
      } else {
         Map<Long, QuestionMeta> result = new HashMap();

         for(Object[] row : this.questionRepository.countAndSumScoreByQuizIds(quizIds)) {
            long quizId = ((Number)row[0]).longValue();
            int count = ((Number)row[1]).intValue();
            BigDecimal sum = this.toBigDecimal(row[2]).setScale(2, RoundingMode.HALF_UP);
            result.put(quizId, new QuestionMeta(count, sum));
         }

         return result;
      }
   }

   private List<Quiz> sortedQuizzes(List<Quiz> quizzes, Map<Long, Chapter> chapterById) {
      return quizzes.stream().sorted(Comparator.comparingInt((quiz) -> {
         Chapter chapter = (Chapter)chapterById.get(quiz.getChapterId());
         return chapter == null ? Integer.MAX_VALUE : chapter.getSortOrder();
      }).thenComparing(Quiz::getId)).toList();
   }

   private double coveredForVideos(Map<Long, VideoProgress> progressByVideo, List<Long> videoIds, Map<Long, Video> videoById) {
      double covered = (double)0.0F;

      for(Long videoId : videoIds) {
         Video video = (Video)videoById.get(videoId);
         VideoProgress progress = (VideoProgress)progressByVideo.get(videoId);
         if (video != null && progress != null) {
            covered += this.cappedCovered(progress.getCoveredSeconds(), video.getDurationSeconds());
         }
      }

      return covered;
   }

   private double cappedCovered(double coveredSeconds, int durationSeconds) {
      return durationSeconds <= 0 ? (double)0.0F : Math.max((double)0.0F, Math.min(coveredSeconds, (double)durationSeconds));
   }

   private int compareProgressRecency(VideoProgress left, VideoProgress right) {
      int byTime = this.compareInstants(left.getUpdatedAt(), right.getUpdatedAt());
      return byTime != 0 ? byTime : Long.compare(left.getVideoId(), right.getVideoId());
   }

   private int compareInstants(Instant left, Instant right) {
      if (left == null && right == null) {
         return 0;
      } else if (left == null) {
         return -1;
      } else {
         return right == null ? 1 : left.compareTo(right);
      }
   }

   private double percent(double coveredSeconds, int totalDurationSeconds) {
      return totalDurationSeconds <= 0 ? (double)0.0F : this.round2(coveredSeconds * (double)100.0F / (double)totalDurationSeconds);
   }

   private boolean completed(double coveredSeconds, int totalDurationSeconds) {
      return totalDurationSeconds > 0 && coveredSeconds > (double)0.0F && coveredSeconds * (double)100.0F / (double)totalDurationSeconds >= (double)90.0F;
   }

   private double percentOfScore(BigDecimal score, BigDecimal maxScore) {
      return score != null && maxScore != null && maxScore.signum() > 0 ? this.round2(score.doubleValue() * (double)100.0F / maxScore.doubleValue()) : (double)0.0F;
   }

   private double rate(int count, int total) {
      return total > 0 ? this.round2((double)count * (double)100.0F / (double)total) : (double)0.0F;
   }

   private double round2(double value) {
      return !Double.isFinite(value) ? (double)0.0F : (double)Math.round(value * (double)100.0F) / (double)100.0F;
   }

   private BigDecimal toBigDecimal(Object value) {
      if (value == null) {
         return BigDecimal.ZERO;
      } else if (value instanceof BigDecimal) {
         BigDecimal decimal = (BigDecimal)value;
         return decimal;
      } else {
         return BigDecimal.valueOf(((Number)value).doubleValue());
      }
   }

   private Instant parseInstant(String raw, String field) {
      if (raw != null && !raw.isBlank()) {
         try {
            return Instant.parse(raw.trim());
         } catch (DateTimeParseException var4) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, field + ": must be an ISO-8601 UTC instant");
         }
      } else {
         return null;
      }
   }

   private void validateRange(Instant from, Instant to) {
      if (from != null && to != null && !from.isBefore(to)) {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "from must be earlier than to");
      }
   }

   private String keywordPattern(String raw) {
      if (raw != null && !raw.isBlank()) {
         String trimmed = raw.trim();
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

   @Generated
   public StatisticsService(final UserRepository userRepository, final CourseRepository courseRepository, final ChapterRepository chapterRepository, final VideoRepository videoRepository, final EnrollmentRepository enrollmentRepository, final VideoProgressRepository videoProgressRepository, final ProgressEventRepository progressEventRepository, final NoteRepository noteRepository, final QuizRepository quizRepository, final QuestionRepository questionRepository, final QuizSubmissionRepository quizSubmissionRepository, final AuditService auditService) {
      this.userRepository = userRepository;
      this.courseRepository = courseRepository;
      this.chapterRepository = chapterRepository;
      this.videoRepository = videoRepository;
      this.enrollmentRepository = enrollmentRepository;
      this.videoProgressRepository = videoProgressRepository;
      this.progressEventRepository = progressEventRepository;
      this.noteRepository = noteRepository;
      this.quizRepository = quizRepository;
      this.questionRepository = questionRepository;
      this.quizSubmissionRepository = quizSubmissionRepository;
      this.auditService = auditService;
   }

   private static record QuestionMeta(int questionCount, BigDecimal maxScore) {
   }

   private static record QuizBest(long submissionCount, BigDecimal bestScore, Instant lastSubmittedAt) {
   }
}
