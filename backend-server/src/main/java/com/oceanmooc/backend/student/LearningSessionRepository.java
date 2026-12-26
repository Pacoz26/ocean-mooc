package com.oceanmooc.backend.student;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LearningSessionRepository extends JpaRepository<LearningSession, Long> {

    Optional<LearningSession> findByIdAndStudentId(Long id, Long studentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from LearningSession s where s.id = :id and s.studentId = :studentId")
    Optional<LearningSession> findByIdAndStudentIdForUpdate(
            @Param("id") Long id,
            @Param("studentId") Long studentId
    );

    List<LearningSession> findByStudentIdAndStatus(Long studentId, LearningSessionStatus status);

    Optional<LearningSession> findByActiveStudentId(Long activeStudentId);
}
