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

   @Query("select e.courseId, e.videoId, coalesce(sum(e.activeSeconds), 0)\nfrom ProgressEvent e\nwhere e.studentId = :studentId\ngroup by e.courseId, e.videoId\n")
   List<Object[]> sumActiveByCourseVideoForStudent(@Param("studentId") Long studentId);

   @Query("select e.studentId, e.videoId, coalesce(sum(e.activeSeconds), 0)\nfrom ProgressEvent e\nwhere e.courseId = :courseId\n  and (:from is null or e.receivedAt >= :from)\n  and (:to is null or e.receivedAt < :to)\ngroup by e.studentId, e.videoId\n")
   List<Object[]> sumActiveByStudentVideoForCourse(@Param("courseId") Long courseId, @Param("from") Instant from, @Param("to") Instant to);

   @Query("select e.studentId, e.videoId, coalesce(sum(e.activeSeconds), 0)\nfrom ProgressEvent e\nwhere e.courseId = :courseId\n  and e.studentId in :studentIds\n  and (:from is null or e.receivedAt >= :from)\n  and (:to is null or e.receivedAt < :to)\ngroup by e.studentId, e.videoId\n")
   List<Object[]> sumActiveByStudentVideoForCourseStudents(@Param("courseId") Long courseId, @Param("studentIds") Collection<Long> studentIds, @Param("from") Instant from, @Param("to") Instant to);
}
