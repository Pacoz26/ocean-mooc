package com.oceanmooc.backend.quiz;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface QuestionOptionRepository extends JpaRepository<QuestionOption, Long> {

    List<QuestionOption> findByQuestionIdOrderBySortOrderAscIdAsc(Long questionId);

    List<QuestionOption> findByQuestionIdInOrderByQuestionIdAscSortOrderAscIdAsc(
            Collection<Long> questionIds
    );
}
