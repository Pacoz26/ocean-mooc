package com.oceanmooc.backend.student;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WatchedIntervalRepository extends JpaRepository<WatchedInterval, Long> {
   List<WatchedInterval> findByVideoProgressIdOrderByStartSecondsAscIdAsc(Long videoProgressId);

   @Modifying(
      flushAutomatically = true
   )
   @Query("delete from WatchedInterval i where i.videoProgressId = :progressId")
   int deleteAllByProgressId(@Param("progressId") Long progressId);
}
