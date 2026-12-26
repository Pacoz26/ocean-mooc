package com.oceanmooc.backend.course;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CourseReviewRepository extends JpaRepository<CourseReview, Long> {

    List<CourseReview> findByCourseIdOrderByIdDesc(Long courseId);

    List<CourseReview> findByCourseIdInOrderByIdDesc(List<Long> courseIds);

    Optional<CourseReview> findTopByCourseIdOrderByIdDesc(Long courseId);

    Optional<CourseReview> findByIdAndCourseId(Long id, Long courseId);

    long countByCourseId(Long courseId);

    void deleteByCourseId(Long courseId);
}
