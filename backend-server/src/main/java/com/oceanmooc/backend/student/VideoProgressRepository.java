package com.oceanmooc.backend.student;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VideoProgressRepository extends JpaRepository<VideoProgress, Long> {

    Optional<VideoProgress> findByStudentIdAndVideoId(Long studentId, Long videoId);

    List<VideoProgress> findByStudentIdAndCourseId(Long studentId, Long courseId);

    List<VideoProgress> findByStudentId(Long studentId);

    List<VideoProgress> findByCourseId(Long courseId);

    List<VideoProgress> findByCourseIdAndStudentIdIn(Long courseId, Collection<Long> studentIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select p from VideoProgress p
            where p.studentId = :studentId and p.videoId = :videoId
            """)
    Optional<VideoProgress> findForUpdate(
            @Param("studentId") Long studentId,
            @Param("videoId") Long videoId
    );
}
