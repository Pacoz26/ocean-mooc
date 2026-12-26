package com.oceanmooc.backend.quiz;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "submission_answer_option",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_submission_answer_option",
                        columnNames = {"submission_answer_id", "option_id"}
                )
        },
        indexes = {
                @Index(
                        name = "idx_submission_answer_option_answer",
                        columnList = "submission_answer_id, sort_order"
                )
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmissionAnswerOption {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "submission_answer_id", nullable = false)
    private Long submissionAnswerId;

    @Column(name = "option_id", nullable = false, length = 64)
    private String optionId;

    @Column(name = "option_text", nullable = false, length = 1000)
    private String text;

    @Column(nullable = false)
    private boolean correct;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;
}
