package com.oceanmooc.backend.quiz;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SubmissionAnswerRepository extends JpaRepository<SubmissionAnswer, Long> {

    List<SubmissionAnswer> findBySubmissionIdOrderBySortOrderAscIdAsc(Long submissionId);
}
