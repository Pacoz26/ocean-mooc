package com.oceanmooc.backend.student;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NoteRepository extends JpaRepository<Note, Long> {

    Optional<Note> findByIdAndStudentId(Long id, Long studentId);

    Optional<Note> findByStudentIdAndRequestId(Long studentId, String requestId);

    boolean existsByCourseId(Long courseId);

    @Query("""
            select n.courseId, count(n.id)
            from Note n
            where n.studentId = :studentId
            group by n.courseId
            """)
    List<Object[]> countByCourseForStudent(@Param("studentId") Long studentId);

    @Query("""
            select n.studentId, count(n.id)
            from Note n
            where n.courseId = :courseId
              and (:from is null or n.createdAt >= :from)
              and (:to is null or n.createdAt < :to)
            group by n.studentId
            """)
    List<Object[]> countByStudentForCourse(
            @Param("courseId") Long courseId,
            @Param("from") Instant from,
            @Param("to") Instant to
    );

    @Query("""
            select n.studentId, count(n.id)
            from Note n
            where n.courseId = :courseId
              and n.studentId in :studentIds
              and (:from is null or n.createdAt >= :from)
              and (:to is null or n.createdAt < :to)
            group by n.studentId
            """)
    List<Object[]> countByStudentForCourseStudents(
            @Param("courseId") Long courseId,
            @Param("studentIds") Collection<Long> studentIds,
            @Param("from") Instant from,
            @Param("to") Instant to
    );

    @Query("""
            select count(n)
            from Note n
            where n.courseId = :courseId
              and (:from is null or n.createdAt >= :from)
              and (:to is null or n.createdAt < :to)
            """)
    long countForCourseRange(
            @Param("courseId") Long courseId,
            @Param("from") Instant from,
            @Param("to") Instant to
    );

    @Query(value = """
            select n from Note n
            where n.studentId = :studentId
              and n.courseId = :courseId
              and (:videoId is null or n.videoId = :videoId)
              and (:pattern is null or lower(n.text) like :pattern escape '!')
            order by n.updatedAt desc, n.id desc
            """,
            countQuery = """
            select count(n) from Note n
            where n.studentId = :studentId
              and n.courseId = :courseId
              and (:videoId is null or n.videoId = :videoId)
              and (:pattern is null or lower(n.text) like :pattern escape '!')
            """)
    Page<Note> search(
            @Param("studentId") Long studentId,
            @Param("courseId") Long courseId,
            @Param("videoId") Long videoId,
            @Param("pattern") String pattern,
            Pageable pageable
    );
}
