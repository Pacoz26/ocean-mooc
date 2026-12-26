package com.oceanmooc.backend.quiz;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.oceanmooc.backend.course.Chapter;
import com.oceanmooc.backend.course.ChapterRepository;
import com.oceanmooc.backend.quiz.dto.QuizResponses;
import com.oceanmooc.backend.user.User;
import com.oceanmooc.backend.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class QuizResultAssembler {

    private final QuizRepository quizRepository;
    private final ChapterRepository chapterRepository;
    private final UserRepository userRepository;
    private final QuizSubmissionRepository submissionRepository;
    private final SubmissionAnswerRepository answerRepository;
    private final SubmissionAnswerOptionRepository optionRepository;

    public QuizResponses.SubmissionResult assemble(QuizSubmission submission) {
        Quiz quiz = quizRepository.findById(submission.getQuizId()).orElse(null);
        Chapter chapter = quiz == null
                ? null
                : chapterRepository.findById(quiz.getChapterId()).orElse(null);
        User student = userRepository.findById(submission.getStudentId()).orElse(null);
        List<SubmissionAnswer> answers =
                answerRepository.findBySubmissionIdOrderBySortOrderAscIdAsc(submission.getId());
        List<Long> answerIds = answers.stream().map(SubmissionAnswer::getId).toList();
        Map<Long, List<SubmissionAnswerOption>> optionsByAnswer = new HashMap<>();
        if (!answerIds.isEmpty()) {
            for (SubmissionAnswerOption option
                    : optionRepository
                    .findBySubmissionAnswerIdInOrderBySubmissionAnswerIdAscSortOrderAscIdAsc(answerIds)) {
                optionsByAnswer.computeIfAbsent(option.getSubmissionAnswerId(), key -> new ArrayList<>())
                        .add(option);
            }
        }
        List<QuizResponses.AnswerResult> answerResults = new ArrayList<>();
        for (SubmissionAnswer answer : answers) {
            List<QuizResponses.OptionSnapshot> snapshots = new ArrayList<>();
            for (SubmissionAnswerOption option : optionsByAnswer.getOrDefault(answer.getId(), List.of())) {
                snapshots.add(new QuizResponses.OptionSnapshot(
                        option.getOptionId(),
                        option.getText(),
                        option.isCorrect()
                ));
            }
            answerResults.add(new QuizResponses.AnswerResult(
                    answer.getQuestionId(),
                    answer.getQuestionType(),
                    answer.getStem(),
                    answer.getExplanation(),
                    answer.getMaxScore(),
                    answer.getEarnedScore(),
                    answer.isCorrect(),
                    answer.getSelectedOptionId(),
                    answer.getBooleanAnswer(),
                    answer.getCorrectOptionId(),
                    answer.getCorrectBoolean(),
                    snapshots
            ));
        }
        return new QuizResponses.SubmissionResult(
                submission.getId(),
                submission.getQuizId(),
                submission.getCourseId(),
                quiz == null ? null : quiz.getChapterId(),
                chapter == null ? null : chapter.getTitle(),
                submission.getStudentId(),
                student == null ? null : student.getUsername(),
                student == null ? null : student.getDisplayName(),
                submission.getRequestId(),
                attemptNumber(submission),
                submission.getSubmittedAt(),
                submission.getScore(),
                submission.getMaxScore(),
                answerResults
        );
    }

    public QuizResponses.SubmissionSummary summarize(QuizSubmission submission) {
        Quiz quiz = quizRepository.findById(submission.getQuizId()).orElse(null);
        Chapter chapter = quiz == null
                ? null
                : chapterRepository.findById(quiz.getChapterId()).orElse(null);
        User student = userRepository.findById(submission.getStudentId()).orElse(null);
        return new QuizResponses.SubmissionSummary(
                submission.getId(),
                submission.getQuizId(),
                submission.getCourseId(),
                quiz == null ? null : quiz.getChapterId(),
                chapter == null ? null : chapter.getTitle(),
                submission.getStudentId(),
                student == null ? null : student.getUsername(),
                student == null ? null : student.getDisplayName(),
                submission.getRequestId(),
                attemptNumber(submission),
                submission.getSubmittedAt(),
                submission.getScore(),
                submission.getMaxScore()
        );
    }

    private int attemptNumber(QuizSubmission submission) {
        long count = submissionRepository.countByStudentIdAndQuizIdAndIdLessThanEqual(
                submission.getStudentId(),
                submission.getQuizId(),
                submission.getId()
        );
        return count > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) count;
    }
}
