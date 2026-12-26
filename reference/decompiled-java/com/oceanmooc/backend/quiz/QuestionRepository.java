package com.oceanmooc.backend.quiz;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface QuestionRepository extends JpaRepository<Question, Long> {
   List<Question> findByQuizIdOrderBySortOrderAscIdAsc(Long quizId);

   long countByQuizId(Long quizId);

   @Query("select q.quizId, count(q.id), coalesce(sum(q.score), 0)\nfrom Question q\nwhere q.quizId in :quizIds\ngroup by q.quizId\n")
   List<Object[]> countAndSumScoreByQuizIds(@Param("quizIds") Collection<Long> quizIds);
}
