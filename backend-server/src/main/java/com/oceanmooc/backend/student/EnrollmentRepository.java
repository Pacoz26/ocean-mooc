package com.oceanmooc.backend.student;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {

    Optional<Enrollment> findByStudentIdAndCourseId(Long studentId, Long courseId);

    boolean existsByStudentIdAndCourseId(Long studentId, Long courseId);

    boolean existsByCourseId(Long courseId);

    long countByCourseId(Long courseId);

    Page<Enrollment> findByStudentId(Long studentId, Pageable pageable);

    List<Enrollment> findByStudentIdOrderByJoinedAtAscIdAsc(Long studentId);

    List<Enrollment> findByCourseIdOrderByJoinedAtAscIdAsc(Long courseId);

    @Query(
            value = """
                    select e from Enrollment e
                    join User u on u.id = e.studentId
                    where e.courseId = :courseId
                      and (:pattern is null
                           or lower(u.username) like :pattern escape '!'
                           or lower(u.displayName) like :pattern escape '!')
                    order by e.joinedAt asc, e.id asc
                    """,
            countQuery = """
                    select count(e) from Enrollment e
                    join User u on u.id = e.studentId
                    where e.courseId = :courseId
                      and (:pattern is null
                           or lower(u.username) like :pattern escape '!'
                           or lower(u.displayName) like :pattern escape '!')
                    """
    )
    Page<Enrollment> searchStudentsForCourse(
            @Param("courseId") Long courseId,
            @Param("pattern") String pattern,
            Pageable pageable
    );

    @Query("""
            select count(e) from Enrollment e
            join User u on u.id = e.studentId
            where e.courseId = :courseId
              and (:pattern is null
                   or lower(u.username) like :pattern escape '!'
                   or lower(u.displayName) like :pattern escape '!')
            """)
    long countStudentsForCourse(
            @Param("courseId") Long courseId,
            @Param("pattern") String pattern
    );

    @Query("""
            select e from Enrollment e
            join User u on u.id = e.studentId
            where e.courseId = :courseId
              and (:pattern is null
                   or lower(u.username) like :pattern escape '!'
                   or lower(u.displayName) like :pattern escape '!')
            order by e.joinedAt asc, e.id asc
            """)
    List<Enrollment> searchAllStudentsForCourse(
            @Param("courseId") Long courseId,
            @Param("pattern") String pattern
    );

    @Query("select e.courseId, count(e.id) from Enrollment e "
            + "where e.courseId in :courseIds group by e.courseId")
    List<Object[]> countByCourseIds(@Param("courseIds") Collection<Long> courseIds);

    @Query("select e.courseId from Enrollment e "
            + "where e.studentId = :studentId and e.courseId in :courseIds")
    List<Long> findEnrolledCourseIds(
            @Param("studentId") Long studentId,
            @Param("courseIds") Collection<Long> courseIds
    );
}
