package com.oceanmooc.backend.student;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProgressEventRepository extends JpaRepository<ProgressEvent, Long> {

    Optional<ProgressEvent> findBySessionIdAndSequence(Long sessionId, int sequence);

    @Query("""
            select e.courseId, e.videoId, coalesce(sum(e.activeSeconds), 0)
            from ProgressEvent e
            where e.studentId = :studentId
            group by e.courseId, e.videoId
            """)
    List<Object[]> sumActiveByCourseVideoForStudent(@Param("studentId") Long studentId);

    @Query("""
            select e.studentId, e.videoId, coalesce(sum(e.activeSeconds), 0)
            from ProgressEvent e
            where e.courseId = :courseId
              and (:from is null or e.receivedAt >= :from)
              and (:to is null or e.receivedAt < :to)
            group by e.studentId, e.videoId
            """)
    List<Object[]> sumActiveByStudentVideoForCourse(
            @Param("courseId") Long courseId,
            @Param("from") Instant from,
            @Param("to") Instant to
    );

    @Query("""
            select e.studentId, e.videoId, coalesce(sum(e.activeSeconds), 0)
            from ProgressEvent e
            where e.courseId = :courseId
              and e.studentId in :studentIds
              and (:from is null or e.receivedAt >= :from)
              and (:to is null or e.receivedAt < :to)
            group by e.studentId, e.videoId
            """)
    List<Object[]> sumActiveByStudentVideoForCourseStudents(
            @Param("courseId") Long courseId,
            @Param("studentIds") Collection<Long> studentIds,
            @Param("from") Instant from,
            @Param("to") Instant to
    );
}
