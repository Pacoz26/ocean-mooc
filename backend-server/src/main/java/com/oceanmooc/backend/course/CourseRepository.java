package com.oceanmooc.backend.course;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CourseRepository extends JpaRepository<Course, Long> {

    Page<Course> findByOwnerId(Long ownerId, Pageable pageable);

    boolean existsByOwnerId(Long ownerId);

    List<Course> findByOwnerId(Long ownerId);

    Page<Course> findByStatus(CourseStatus status, Pageable pageable);

    Optional<Course> findByIdAndStatus(Long id, CourseStatus status);

    @Query(value = """
            select c from Course c
            join User u on u.id = c.ownerId
            where c.status = :status
              and (:categoryId is null or c.categoryId = :categoryId)
              and (:pattern is null
                   or lower(c.courseName) like :pattern escape '!'
                   or lower(u.displayName) like :pattern escape '!'
                   or lower(u.username) like :pattern escape '!')
            order by (select count(e.id) from Enrollment e where e.courseId = c.id) desc,
                     c.id asc
            """,
            countQuery = """
            select count(c) from Course c
            join User u on u.id = c.ownerId
            where c.status = :status
              and (:categoryId is null or c.categoryId = :categoryId)
              and (:pattern is null
                   or lower(c.courseName) like :pattern escape '!'
                   or lower(u.displayName) like :pattern escape '!'
                   or lower(u.username) like :pattern escape '!')
            """)
    Page<Course> searchPublishedByPopularity(
            @Param("status") CourseStatus status,
            @Param("categoryId") Long categoryId,
            @Param("pattern") String pattern,
            Pageable pageable
    );

    @Query(value = """
            select c from Course c
            join User u on u.id = c.ownerId
            where c.status = :status
              and (:categoryId is null or c.categoryId = :categoryId)
              and (:pattern is null
                   or lower(c.courseName) like :pattern escape '!'
                   or lower(u.displayName) like :pattern escape '!'
                   or lower(u.username) like :pattern escape '!')
            order by c.firstPublishedAt desc, c.id desc
            """,
            countQuery = """
            select count(c) from Course c
            join User u on u.id = c.ownerId
            where c.status = :status
              and (:categoryId is null or c.categoryId = :categoryId)
              and (:pattern is null
                   or lower(c.courseName) like :pattern escape '!'
                   or lower(u.displayName) like :pattern escape '!'
                   or lower(u.username) like :pattern escape '!')
            """)
    Page<Course> searchPublishedByLatest(
            @Param("status") CourseStatus status,
            @Param("categoryId") Long categoryId,
            @Param("pattern") String pattern,
            Pageable pageable
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Course c where c.id = :id")
    Optional<Course> findByIdForUpdate(@Param("id") Long id);

    Optional<Course> findByIdAndOwnerId(Long id, Long ownerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Course c where c.id = :id and c.ownerId = :ownerId")
    Optional<Course> findByIdAndOwnerIdForUpdate(
            @Param("id") Long id,
            @Param("ownerId") Long ownerId
    );

    boolean existsByCategoryId(Long categoryId);

    boolean existsByOwnerIdAndCourseNameIgnoreCase(Long ownerId, String courseName);
}
