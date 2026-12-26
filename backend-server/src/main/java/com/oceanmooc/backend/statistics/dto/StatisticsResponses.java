package com.oceanmooc.backend.statistics.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.oceanmooc.backend.course.CourseStatus;

public final class StatisticsResponses {

    private StatisticsResponses() {
    }

    public record ResumeInfo(
            Long videoId,
            Long chapterId,
            String videoTitle,
            double positionSeconds,
            Instant updatedAt
    ) {
    }

    public record QuizFeedback(
            Long quizId,
            Long chapterId,
            String chapterTitle,
            BigDecimal maxScore,
            long submissionCount,
            BigDecimal bestScore,
            Double bestPercent,
            Instant lastSubmittedAt
    ) {
    }

    public record StudentCourseStat(
            Long courseId,
            String courseName,
            String teacherName,
            CourseStatus status,
            boolean available,
            Instant joinedAt,
            int chapterCount,
            int videoCount,
            int totalDurationSeconds,
            double coveredSeconds,
            double progressPercent,
            boolean completed,
            double activeSeconds,
            ResumeInfo resume,
            List<QuizFeedback> quizzes,
            long noteCount
    ) {
    }

    public record StudentOverview(
            Long studentId,
            String username,
            String displayName,
            double totalActiveSeconds,
            int enrolledCourseCount,
            int completedCourseCount,
            double totalCoveredSeconds,
            int totalCourseDurationSeconds,
            List<StudentCourseStat> courses
    ) {
    }

    public record DistributionBucket(
            String label,
            double minPercent,
            Double maxExclusive,
            int studentCount,
            double percentOfStudents
    ) {
    }

    public record ChapterStat(
            Long chapterId,
            String title,
            int sortOrder,
            int videoCount,
            int totalDurationSeconds,
            Double averageProgressPercent,
            int completedStudentCount,
            double activeSeconds
    ) {
    }

    public record QuizStat(
            Long quizId,
            Long chapterId,
            String chapterTitle,
            int questionCount,
            BigDecimal maxScore,
            Double averageScore,
            Double averagePercent,
            int submittedStudentCount,
            int enrolledCount,
            long submissionCount
    ) {
    }

    public record TeacherCourseStatistics(
            Long courseId,
            String courseName,
            Instant from,
            Instant to,
            int enrolledCount,
            Double averageProgressPercent,
            int completedStudentCount,
            Double completedRatePercent,
            Double averageActiveSeconds,
            double totalActiveSeconds,
            long noteCount,
            long quizSubmissionCount,
            Integer quizSubmitterCount,
            Double averageQuizPercent,
            List<DistributionBucket> distribution,
            List<ChapterStat> chapters,
            List<QuizStat> quizzes
    ) {
    }

    public record StudentVideoProgress(
            Long videoId,
            Long chapterId,
            String title,
            int durationSeconds,
            double coveredSeconds,
            double progressPercent,
            boolean completed,
            double activeSeconds
    ) {
    }

    public record StudentQuizBest(
            Long quizId,
            String chapterTitle,
            BigDecimal bestScore,
            BigDecimal maxScore,
            Double bestPercent,
            long submissionCount
    ) {
    }

    public record TeacherStudentRow(
            Long studentId,
            String username,
            String displayName,
            Instant joinedAt,
            int videoCount,
            int totalDurationSeconds,
            double coveredSeconds,
            double progressPercent,
            boolean completed,
            double activeSeconds,
            long noteCount,
            List<StudentQuizBest> quizzes,
            List<StudentVideoProgress> videos
    ) {
    }
}
