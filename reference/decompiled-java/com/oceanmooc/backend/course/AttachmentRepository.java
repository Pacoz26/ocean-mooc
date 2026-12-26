package com.oceanmooc.backend.course;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AttachmentRepository extends JpaRepository<Attachment, Long> {
   List<Attachment> findByChapterIdOrderBySortOrderAscIdAsc(Long chapterId);

   List<Attachment> findByChapterIdInOrderByChapterIdAscSortOrderAscIdAsc(Collection<Long> chapterIds);

   Optional<Attachment> findByIdAndChapterId(Long id, Long chapterId);

   List<Attachment> findByChapterIdAndIdIn(Long chapterId, Collection<Long> ids);

   @Modifying(
      flushAutomatically = true
   )
   @Query("update Attachment a\nset a.sortOrder = :sortOrder, a.updatedAt = :updatedAt\nwhere a.id = :id and a.chapterId = :chapterId\n")
   int updateSortOrder(@Param("id") Long id, @Param("chapterId") Long chapterId, @Param("sortOrder") Integer sortOrder, @Param("updatedAt") Instant updatedAt);

   @Modifying(
      flushAutomatically = true
   )
   @Query("delete from Attachment a where a.chapterId = :chapterId")
   int deleteByChapterId(@Param("chapterId") Long chapterId);

   @Modifying(
      flushAutomatically = true
   )
   @Query("delete from Attachment a\nwhere a.chapterId in (\n    select c.id from Chapter c where c.courseId = :courseId\n)\n")
   int deleteByCourseId(@Param("courseId") Long courseId);
}
