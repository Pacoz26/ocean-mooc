package com.oceanmooc.backend.quiz;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface QuizSubmissionRepository extends JpaRepository<QuizSubmission, Long> {

    Optional<QuizSubmission> findByIdAndStudentId(Long id, Long studentId);

    Optional<QuizSubmission> findByIdAndCourseId(Long id, Long courseId);

    Optional<QuizSubmission> findByStudentIdAndRequestId(Long studentId, String requestId);

    long countByStudentIdAndQuizIdAndIdLessThanEqual(
            Long studentId,
            Long quizId,
            Long id
    );

    List<QuizSubmission> findByStudentIdAndQuizIdOrderByIdAsc(Long studentId, Long quizId);

    @Query("""
            select s.courseId, s.quizId, count(s.id), max(s.score), max(s.submittedAt)
            from QuizSubmission s
            where s.studentId = :studentId
            group by s.courseId, s.quizId
            """)
    List<Object[]> bestByQuizForStudent(@Param("studentId") Long studentId);

    @Query("""
            select s.quizId, s.studentId, count(s.id), max(s.score), max(s.submittedAt)
            from QuizSubmission s
            where s.courseId = :courseId
              and (:from is null or s.submittedAt >= :from)
              and (:to is null or s.submittedAt < :to)
            group by s.quizId, s.studentId
            """)
    List<Object[]> bestByQuizStudentForCourse(
            @Param("courseId") Long courseId,
            @Param("from") Instant from,
            @Param("to") Instant to
    );

    @Query("""
            select s.quizId, s.studentId, count(s.id), max(s.score), max(s.submittedAt)
            from QuizSubmission s
            where s.courseId = :courseId
              and s.studentId in :studentIds
              and (:from is null or s.submittedAt >= :from)
              and (:to is null or s.submittedAt < :to)
            group by s.quizId, s.studentId
            """)
    List<Object[]> bestByQuizStudentForCourseStudents(
            @Param("courseId") Long courseId,
            @Param("studentIds") Collection<Long> studentIds,
            @Param("from") Instant from,
            @Param("to") Instant to
    );

    @Query(
            value = """
                    select s from QuizSubmission s
                    where s.studentId = :studentId
                      and (:courseId is null or s.courseId = :courseId)
                      and (:quizId is null or s.quizId = :quizId)
                    order by s.submittedAt desc, s.id desc
                    """,
            countQuery = """
                    select count(s) from QuizSubmission s
                    where s.studentId = :studentId
                      and (:courseId is null or s.courseId = :courseId)
                      and (:quizId is null or s.quizId = :quizId)
                    """
    )
    Page<QuizSubmission> searchForStudent(
            @Param("studentId") Long studentId,
            @Param("courseId") Long courseId,
            @Param("quizId") Long quizId,
            Pageable pageable
    );

    @Query(
            value = """
                    select s from QuizSubmission s
                    where s.courseId = :courseId
                      and (:chapterId is null
                           or exists (select q.id from Quiz q
                                      where q.id = s.quizId and q.chapterId = :chapterId))
                      and (:quizId is null or s.quizId = :quizId)
                      and (:studentId is null or s.studentId = :studentId)
                    order by s.submittedAt desc, s.id desc
                    """,
            countQuery = """
                    select count(s) from QuizSubmission s
                    where s.courseId = :courseId
                      and (:chapterId is null
                           or exists (select q.id from Quiz q
                                      where q.id = s.quizId and q.chapterId = :chapterId))
                      and (:quizId is null or s.quizId = :quizId)
                      and (:studentId is null or s.studentId = :studentId)
                    """
    )
    Page<QuizSubmission> searchForCourse(
            @Param("courseId") Long courseId,
            @Param("chapterId") Long chapterId,
            @Param("quizId") Long quizId,
            @Param("studentId") Long studentId,
            Pageable pageable
    );
}
