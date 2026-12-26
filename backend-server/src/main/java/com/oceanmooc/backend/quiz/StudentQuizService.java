package com.oceanmooc.backend.quiz;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.oceanmooc.backend.common.BusinessException;
import com.oceanmooc.backend.common.ErrorCode;
import com.oceanmooc.backend.course.Chapter;
import com.oceanmooc.backend.course.ChapterRepository;
import com.oceanmooc.backend.course.Course;
import com.oceanmooc.backend.course.CourseRepository;
import com.oceanmooc.backend.course.CourseStatus;
import com.oceanmooc.backend.course.dto.PageResponse;
import com.oceanmooc.backend.quiz.QuizDigest.NormalizedAnswer;
import com.oceanmooc.backend.quiz.dto.QuizRequests;
import com.oceanmooc.backend.quiz.dto.QuizResponses;
import com.oceanmooc.backend.student.EnrollmentRepository;
import com.oceanmooc.backend.user.User;
import com.oceanmooc.backend.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StudentQuizService {

    private static final int MAX_REQUEST_ID_LENGTH = 128;

    private final Clock clock;
    private final UserRepository userRepository;
    private final CourseRepository courseRepository;
    private final ChapterRepository chapterRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final QuizRepository quizRepository;
    private final QuestionRepository questionRepository;
    private final QuestionOptionRepository optionRepository;
    private final QuizSubmissionRepository submissionRepository;
    private final SubmissionAnswerRepository answerRepository;
    private final SubmissionAnswerOptionRepository answerOptionRepository;
    private final QuizResultAssembler resultAssembler;

    @Transactional(readOnly = true)
    public QuizResponses.StudentQuizView getQuiz(String username, Long quizId) {
        User student = currentUser(username);
        validateQuizId(quizId);
        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Quiz not found"));
        Course course = courseRepository.findById(quiz.getCourseId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
        if (course.getStatus() != CourseStatus.PUBLISHED) {
            throw new BusinessException(
                    ErrorCode.QUIZ_STATE_CONFLICT,
                    "Course is not available"
            );
        }
        requireEnrollment(student.getId(), course.getId());
        Instant now = now();
        requireOpen(quiz, now);
        Chapter chapter = chapterRepository.findById(quiz.getChapterId()).orElse(null);
        List<Question> questions =
                questionRepository.findByQuizIdOrderBySortOrderAscIdAsc(quiz.getId());
        Map<Long, List<QuestionOption>> optionsByQuestion = loadOptions(questions);
        List<QuizResponses.StudentQuestionView> questionViews = new ArrayList<>();
        for (Question question : questions) {
            List<QuizResponses.OptionView> options = new ArrayList<>();
            for (QuestionOption option : optionsByQuestion.getOrDefault(question.getId(), List.of())) {
                options.add(new QuizResponses.OptionView(option.getOptionId(), option.getText()));
            }
            questionViews.add(new QuizResponses.StudentQuestionView(
                    question.getId(),
                    question.getType(),
                    question.getStem(),
                    question.getScore(),
                    options
            ));
        }
        return new QuizResponses.StudentQuizView(
                quiz.getId(),
                quiz.getCourseId(),
                quiz.getChapterId(),
                chapter == null ? null : chapter.getTitle(),
                course.getCourseName(),
                quiz.getOpenAt(),
                quiz.getCloseAt(),
                now,
                questionViews
        );
    }

    @Transactional
    public QuizResponses.SubmissionResult submit(
            String username,
            Long quizId,
            QuizRequests.SubmissionCreate request
    ) {
        User student = currentUser(username);
        validateQuizId(quizId);
        if (request == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "request body is required");
        }
        String requestId = validateRequestId(request.requestId());
        if (request.answers() == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "answers: is required");
        }
        Map<Long, NormalizedAnswer> normalizedAnswers = normalizeAnswers(request.answers());
        String digest = QuizDigest.submissionDigest(quizId, normalizedAnswers);

        // Serialize submissions per student so requestId retries cannot create duplicates.
        userRepository.findByIdForUpdate(student.getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "User not found"));
        QuizSubmission existing = submissionRepository
                .findByStudentIdAndRequestId(student.getId(), requestId)
                .orElse(null);
        if (existing != null) {
            if (!existing.getRequestDigest().equals(digest)) {
                throw new BusinessException(
                        ErrorCode.REQUEST_CONFLICT,
                        "requestId already used with a different payload"
                );
            }
            return resultAssembler.assemble(existing);
        }

        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Quiz not found"));
        Course course = courseRepository.findByIdForUpdate(quiz.getCourseId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
        if (course.getStatus() != CourseStatus.PUBLISHED) {
            throw new BusinessException(
                    ErrorCode.QUIZ_STATE_CONFLICT,
                    "Course is not available"
            );
        }
        requireEnrollment(student.getId(), course.getId());
        Instant now = now();
        requireOpen(quiz, now);

        List<Question> questions =
                questionRepository.findByQuizIdOrderBySortOrderAscIdAsc(quiz.getId());
        if (questions.isEmpty()) {
            throw new BusinessException(
                    ErrorCode.QUIZ_STATE_CONFLICT,
                    "Quiz has no questions"
            );
        }
        Map<Long, List<QuestionOption>> optionsByQuestion = loadOptions(questions);
        Map<Long, Question> questionById = new HashMap<>();
        for (Question question : questions) {
            questionById.put(question.getId(), question);
        }
        for (NormalizedAnswer answer : normalizedAnswers.values()) {
            Question question = questionById.get(answer.questionId());
            if (question == null) {
                throw new BusinessException(
                        ErrorCode.VALIDATION_ERROR,
                        "questionId does not belong to quiz: " + answer.questionId()
                );
            }
            if (question.getType() == QuestionType.SINGLE) {
                if (answer.selectedOptionId() == null) {
                    throw new BusinessException(
                            ErrorCode.VALIDATION_ERROR,
                            "SINGLE question requires selectedOptionId"
                    );
                }
                boolean belongs = optionsByQuestion.getOrDefault(question.getId(), List.of())
                        .stream()
                        .anyMatch(option -> option.getOptionId().equals(answer.selectedOptionId()));
                if (!belongs) {
                    throw new BusinessException(
                            ErrorCode.VALIDATION_ERROR,
                            "selectedOptionId does not belong to question " + question.getId()
                    );
                }
            } else {
                if (answer.booleanAnswer() == null) {
                    throw new BusinessException(
                            ErrorCode.VALIDATION_ERROR,
                            "TRUE_FALSE question requires booleanAnswer"
                    );
                }
            }
        }

        BigDecimal score = BigDecimal.ZERO.setScale(2);
        BigDecimal maxScore = BigDecimal.ZERO.setScale(2);
        for (Question question : questions) {
            maxScore = maxScore.add(question.getScore());
        }
        QuizSubmission submission = submissionRepository.saveAndFlush(QuizSubmission.builder()
                .quizId(quiz.getId())
                .courseId(course.getId())
                .studentId(student.getId())
                .requestId(requestId)
                .requestDigest(digest)
                .score(BigDecimal.ZERO.setScale(2))
                .maxScore(maxScore)
                .submittedAt(now)
                .build());

        BigDecimal earnedTotal = BigDecimal.ZERO.setScale(2);
        for (int index = 0; index < questions.size(); index++) {
            Question question = questions.get(index);
            NormalizedAnswer answer = normalizedAnswers.get(question.getId());
            List<QuestionOption> options = optionsByQuestion.getOrDefault(question.getId(), List.of());
            String correctOptionId = null;
            Boolean correctBoolean = null;
            String selectedOptionId = null;
            Boolean booleanAnswer = null;
            boolean correct;
            if (question.getType() == QuestionType.SINGLE) {
                correctOptionId = options.stream()
                        .filter(QuestionOption::isCorrect)
                        .map(QuestionOption::getOptionId)
                        .findFirst()
                        .orElse(null);
                selectedOptionId = answer == null ? null : answer.selectedOptionId();
                correct = selectedOptionId != null && Objects.equals(selectedOptionId, correctOptionId);
            } else {
                correctBoolean = question.getCorrectBoolean();
                booleanAnswer = answer == null ? null : answer.booleanAnswer();
                correct = booleanAnswer != null && Objects.equals(booleanAnswer, correctBoolean);
            }
            BigDecimal earned = correct ? question.getScore() : BigDecimal.ZERO.setScale(2);
            earnedTotal = earnedTotal.add(earned);
            SubmissionAnswer savedAnswer = answerRepository.saveAndFlush(SubmissionAnswer.builder()
                    .submissionId(submission.getId())
                    .questionId(question.getId())
                    .questionType(question.getType())
                    .stem(question.getStem())
                    .explanation(question.getExplanation())
                    .maxScore(question.getScore())
                    .sortOrder(index)
                    .correctOptionId(correctOptionId)
                    .correctBoolean(correctBoolean)
                    .selectedOptionId(selectedOptionId)
                    .booleanAnswer(booleanAnswer)
                    .correct(correct)
                    .earnedScore(earned)
                    .build());
            List<SubmissionAnswerOption> snapshots = new ArrayList<>();
            for (int optionIndex = 0; optionIndex < options.size(); optionIndex++) {
                QuestionOption option = options.get(optionIndex);
                snapshots.add(SubmissionAnswerOption.builder()
                        .submissionAnswerId(savedAnswer.getId())
                        .optionId(option.getOptionId())
                        .text(option.getText())
                        .correct(option.isCorrect())
                        .sortOrder(optionIndex)
                        .build());
            }
            if (!snapshots.isEmpty()) {
                answerOptionRepository.saveAllAndFlush(snapshots);
            }
        }
        score = earnedTotal;
        submission.setScore(score);
        submissionRepository.saveAndFlush(submission);
        return resultAssembler.assemble(submission);
    }

    @Transactional(readOnly = true)
    public PageResponse<QuizResponses.SubmissionSummary> listOwnSubmissions(
            String username,
            Long courseId,
            Long quizId,
            int page,
            int size
    ) {
        User student = currentUser(username);
        validatePage(page, size);
        validateOptionalPositive(courseId, "courseId");
        validateOptionalPositive(quizId, "quizId");
        Pageable pageable = PageRequest.of(page, size);
        Page<QuizSubmission> result = submissionRepository.searchForStudent(
                student.getId(),
                courseId,
                quizId,
                pageable
        );
        List<QuizResponses.SubmissionSummary> items = result.getContent().stream()
                .map(resultAssembler::summarize)
                .toList();
        return PageResponse.of(
                items,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public QuizResponses.SubmissionResult getOwnSubmission(String username, Long submissionId) {
        User student = currentUser(username);
        if (submissionId == null || submissionId <= 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "submissionId: must be positive");
        }
        QuizSubmission submission = submissionRepository
                .findByIdAndStudentId(submissionId, student.getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Submission not found"));
        return resultAssembler.assemble(submission);
    }

    @Transactional(readOnly = true)
    public QuizResponses.SubmissionResult getByRequest(String username, String requestId) {
        User student = currentUser(username);
        String normalized = validateRequestId(requestId);
        QuizSubmission submission = submissionRepository
                .findByStudentIdAndRequestId(student.getId(), normalized)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Submission not found"));
        return resultAssembler.assemble(submission);
    }

    private Map<Long, NormalizedAnswer> normalizeAnswers(List<QuizRequests.AnswerInput> answers) {
        Map<Long, NormalizedAnswer> normalized = new HashMap<>();
        for (int index = 0; index < answers.size(); index++) {
            QuizRequests.AnswerInput answer = answers.get(index);
            if (answer == null || answer.questionId() == null || answer.questionId() <= 0) {
                throw new BusinessException(
                        ErrorCode.VALIDATION_ERROR,
                        "answers[" + index + "].questionId: must be positive"
                );
            }
            if (normalized.containsKey(answer.questionId())) {
                throw new BusinessException(
                        ErrorCode.VALIDATION_ERROR,
                        "answers: duplicate questionId " + answer.questionId()
                );
            }
            String selected = answer.selectedOptionId() == null
                    ? null
                    : answer.selectedOptionId().trim();
            if (selected != null && selected.isEmpty()) {
                selected = null;
            }
            Boolean booleanAnswer = answer.booleanAnswer();
            if ((selected == null) == (booleanAnswer == null)) {
                throw new BusinessException(
                        ErrorCode.VALIDATION_ERROR,
                        "answers[" + index + "]: provide exactly one of selectedOptionId or booleanAnswer"
                );
            }
            normalized.put(
                    answer.questionId(),
                    new NormalizedAnswer(answer.questionId(), selected, booleanAnswer)
            );
        }
        return normalized;
    }

    private Map<Long, List<QuestionOption>> loadOptions(List<Question> questions) {
        Map<Long, List<QuestionOption>> result = new HashMap<>();
        if (questions.isEmpty()) {
            return result;
        }
        List<Long> questionIds = questions.stream().map(Question::getId).toList();
        for (QuestionOption option
                : optionRepository.findByQuestionIdInOrderByQuestionIdAscSortOrderAscIdAsc(questionIds)) {
            result.computeIfAbsent(option.getQuestionId(), key -> new ArrayList<>()).add(option);
        }
        return result;
    }

    private void requireOpen(Quiz quiz, Instant now) {
        if (quiz.getOpenAt() != null && now.isBefore(quiz.getOpenAt())) {
            throw new BusinessException(
                    ErrorCode.QUIZ_STATE_CONFLICT,
                    "Quiz is not open yet"
            );
        }
        if (quiz.getCloseAt() != null && !now.isBefore(quiz.getCloseAt())) {
            throw new BusinessException(
                    ErrorCode.QUIZ_STATE_CONFLICT,
                    "Quiz is closed"
            );
        }
    }

    private void requireEnrollment(Long studentId, Long courseId) {
        if (!enrollmentRepository.existsByStudentIdAndCourseId(studentId, courseId)) {
            throw new BusinessException(
                    ErrorCode.ENROLLMENT_REQUIRED,
                    "Enrollment required to access quizzes"
            );
        }
    }

    private String validateRequestId(String requestId) {
        if (requestId == null || requestId.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "requestId: must not be blank");
        }
        String trimmed = requestId.trim();
        if (trimmed.length() > MAX_REQUEST_ID_LENGTH) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "requestId: must be at most " + MAX_REQUEST_ID_LENGTH + " characters"
            );
        }
        return trimmed;
    }

    private User currentUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "User not found"));
    }

    private void validateQuizId(Long quizId) {
        if (quizId == null || quizId <= 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "quizId: must be positive");
        }
    }

    private void validatePage(int page, int size) {
        if (page < 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "page: must be >= 0");
        }
        if (size < 1 || size > 100) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "size: must be between 1 and 100"
            );
        }
    }

    private void validateOptionalPositive(Long value, String field) {
        if (value != null && value <= 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, field + ": must be positive");
        }
    }

    private Instant now() {
        return Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
    }
}
