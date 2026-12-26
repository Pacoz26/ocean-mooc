package com.oceanmooc.backend.course;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VideoRepository extends JpaRepository<Video, Long> {
   List<Video> findByChapterIdOrderBySortOrderAscIdAsc(Long chapterId);

   List<Video> findByChapterIdInOrderByChapterIdAscSortOrderAscIdAsc(Collection<Long> chapterIds);

   Optional<Video> findByIdAndChapterId(Long id, Long chapterId);

   List<Video> findByChapterIdAndIdIn(Long chapterId, Collection<Long> ids);

   @Modifying(
      flushAutomatically = true
   )
   @Query("update Video v\nset v.sortOrder = :sortOrder, v.updatedAt = :updatedAt\nwhere v.id = :id and v.chapterId = :chapterId\n")
   int updateSortOrder(@Param("id") Long id, @Param("chapterId") Long chapterId, @Param("sortOrder") Integer sortOrder, @Param("updatedAt") Instant updatedAt);

   @Modifying(
      flushAutomatically = true
   )
   @Query("delete from Video v where v.chapterId = :chapterId")
   int deleteByChapterId(@Param("chapterId") Long chapterId);

   @Modifying(
      flushAutomatically = true
   )
   @Query("delete from Video v\nwhere v.chapterId in (\n    select c.id from Chapter c where c.courseId = :courseId\n)\n")
   int deleteByCourseId(@Param("courseId") Long courseId);
}
