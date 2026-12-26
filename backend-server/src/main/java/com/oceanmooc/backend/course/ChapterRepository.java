package com.oceanmooc.backend.course;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChapterRepository extends JpaRepository<Chapter, Long> {

    List<Chapter> findByCourseIdOrderBySortOrderAscIdAsc(Long courseId);

    List<Chapter> findByCourseIdInOrderByCourseIdAscSortOrderAscIdAsc(Collection<Long> courseIds);

    Optional<Chapter> findByIdAndCourseId(Long id, Long courseId);

    List<Chapter> findByCourseIdAndIdIn(Long courseId, Collection<Long> ids);

    @Modifying(flushAutomatically = true)
    @Query("""
            update Chapter c
            set c.sortOrder = :sortOrder, c.updatedAt = :updatedAt
            where c.id = :id and c.courseId = :courseId
            """)
    int updateSortOrder(
            @Param("id") Long id,
            @Param("courseId") Long courseId,
            @Param("sortOrder") Integer sortOrder,
            @Param("updatedAt") Instant updatedAt
    );

    @Modifying(flushAutomatically = true)
    @Query("delete from Chapter c where c.courseId = :courseId")
    int deleteByCourseId(@Param("courseId") Long courseId);
}
