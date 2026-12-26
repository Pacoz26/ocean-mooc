package com.oceanmooc.backend.quiz;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface QuizRepository extends JpaRepository<Quiz, Long> {

    Optional<Quiz> findByChapterIdAndCourseId(Long chapterId, Long courseId);

    Optional<Quiz> findByIdAndCourseId(Long id, Long courseId);

    List<Quiz> findByCourseId(Long courseId);

    List<Quiz> findByCourseIdIn(Collection<Long> courseIds);
}
