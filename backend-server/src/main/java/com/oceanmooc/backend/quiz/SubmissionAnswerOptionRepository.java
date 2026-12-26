package com.oceanmooc.backend.quiz;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SubmissionAnswerOptionRepository extends JpaRepository<SubmissionAnswerOption, Long> {

    List<SubmissionAnswerOption> findBySubmissionAnswerIdInOrderBySubmissionAnswerIdAscSortOrderAscIdAsc(
            Collection<Long> submissionAnswerIds
    );
}
