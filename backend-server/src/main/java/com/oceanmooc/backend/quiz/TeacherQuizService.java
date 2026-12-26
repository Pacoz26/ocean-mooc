package com.oceanmooc.backend.quiz;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.oceanmooc.backend.common.BusinessException;
import com.oceanmooc.backend.common.ErrorCode;
import com.oceanmooc.backend.course.Chapter;
import com.oceanmooc.backend.course.ChapterRepository;
import com.oceanmooc.backend.course.Course;
import com.oceanmooc.backend.course.CourseRepository;
import com.oceanmooc.backend.course.CourseStatus;
import com.oceanmooc.backend.course.dto.PageResponse;
import com.oceanmooc.backend.quiz.dto.QuizRequests;
import com.oceanmooc.backend.quiz.dto.QuizResponses;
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
public class TeacherQuizService {

    private static final int MAX_QUESTIONS = 100;
    private static final int MAX_OPTIONS = 20;
    private static final BigDecimal MAX_SCORE = new BigDecimal("9999.99");

    private final Clock clock;
    private final UserRepository userRepository;
    private final CourseRepository courseRepository;
    private final ChapterRepository chapterRepository;
    private final QuizRepository quizRepository;
    private final QuestionRepository questionRepository;
    private final QuestionOptionRepository optionRepository;
    private final QuizSubmissionRepository submissionRepository;
    private final QuizResultAssembler resultAssembler;

    @Transactional(readOnly = true)
    public QuizResponses.TeacherQuizView getQuiz(
            String username,
            Long courseId,
            Long chapterId
    ) {
        User owner = currentUser(username);
        requireOwnedCourse(owner.getId(), courseId);
        requireChapter(courseId, chapterId);
        Quiz quiz = quizRepository.findByChapterIdAndCourseId(chapterId, courseId).orElse(null);
        return quiz == null ? null : toTeacherView(quiz);
    }

    @Transactional
    public QuizResponses.TeacherQuizView saveQuiz(
            String username,
            Long courseId,
            Long chapterId,
            QuizRequests.QuizSave request
    ) {
        User owner = currentUser(username);
        Course course = courseRepository.findByIdAndOwnerIdForUpdate(courseId, owner.getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
        if (course.getStatus() != CourseStatus.DRAFT || course.isEverPublished()) {
            throw new BusinessException(
                    ErrorCode.COURSE_STATE_CONFLICT,
                    "Quiz can only be edited while the course is a never-published draft"
            );
        }
        requireChapter(courseId, chapterId);
        if (request == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "request body is required");
        }
        if (request.openAt() != null
                && request.closeAt() != null
                && !request.openAt().isBefore(request.closeAt())) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "openAt: must be earlier than closeAt"
            );
        }
        List<NormalizedQuestion> normalized = normalizeQuestions(request.questions());
        Instant now = Instant.now(clock).truncatedTo(ChronoUnit.MICROS);

        Quiz quiz = quizRepository.findByChapterIdAndCourseId(chapterId, courseId).orElse(null);
        if (quiz == null) {
            quiz = quizRepository.saveAndFlush(Quiz.builder()
                    .courseId(courseId)
                    .chapterId(chapterId)
                    .openAt(request.openAt())
                    .closeAt(request.closeAt())
                    .createdAt(now)
                    .updatedAt(now)
                    .build());
        } else {
            List<Question> oldQuestions =
                    questionRepository.findByQuizIdOrderBySortOrderAscIdAsc(quiz.getId());
            if (!oldQuestions.isEmpty()) {
                List<Long> questionIds = oldQuestions.stream().map(Question::getId).toList();
                List<QuestionOption> oldOptions = optionRepository
                        .findByQuestionIdInOrderByQuestionIdAscSortOrderAscIdAsc(questionIds);
                optionRepository.deleteAll(oldOptions);
                optionRepository.flush();
                questionRepository.deleteAll(oldQuestions);
                questionRepository.flush();
            }
            quiz.setOpenAt(request.openAt());
            quiz.setCloseAt(request.closeAt());
            quiz.setUpdatedAt(now);
            quizRepository.saveAndFlush(quiz);
        }

        for (int index = 0; index < normalized.size(); index++) {
            NormalizedQuestion item = normalized.get(index);
            Question saved = questionRepository.saveAndFlush(Question.builder()
                    .quizId(quiz.getId())
                    .type(item.type())
                    .stem(item.stem())
                    .explanation(item.explanation())
                    .score(item.score())
                    .correctBoolean(item.correctBoolean())
                    .sortOrder(index)
                    .createdAt(now)
                    .updatedAt(now)
                    .build());
            List<QuestionOption> options = new ArrayList<>();
            for (int optionIndex = 0; optionIndex < item.options().size(); optionIndex++) {
                NormalizedOption option = item.options().get(optionIndex);
                options.add(QuestionOption.builder()
                        .questionId(saved.getId())
                        .optionId(option.optionId())
                        .text(option.text())
                        .correct(item.correctOptionIds().contains(option.optionId()))
                        .sortOrder(optionIndex)
                        .build());
            }
            if (!options.isEmpty()) {
                optionRepository.saveAllAndFlush(options);
            }
        }
        return toTeacherView(quiz);
    }

    @Transactional(readOnly = true)
    public PageResponse<QuizResponses.SubmissionSummary> listSubmissions(
            String username,
            Long courseId,
            Long chapterId,
            Long quizId,
            Long studentId,
            int page,
            int size
    ) {
        User owner = currentUser(username);
        requireOwnedCourse(owner.getId(), courseId);
        validatePage(page, size);
        validateOptionalPositive(chapterId, "chapterId");
        validateOptionalPositive(quizId, "quizId");
        validateOptionalPositive(studentId, "studentId");
        if (chapterId != null) {
            requireChapter(courseId, chapterId);
        }
        if (quizId != null && quizRepository.findByIdAndCourseId(quizId, courseId).isEmpty()) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Quiz not found");
        }
        Pageable pageable = PageRequest.of(page, size);
        Page<QuizSubmission> result = submissionRepository.searchForCourse(
                courseId,
                chapterId,
                quizId,
                studentId,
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
    public QuizResponses.SubmissionResult getSubmissionDetail(
            String username,
            Long courseId,
            Long submissionId
    ) {
        User owner = currentUser(username);
        requireOwnedCourse(owner.getId(), courseId);
        if (submissionId == null || submissionId <= 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "submissionId: must be positive");
        }
        QuizSubmission submission = submissionRepository.findByIdAndCourseId(submissionId, courseId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Submission not found"));
        return resultAssembler.assemble(submission);
    }

    private QuizResponses.TeacherQuizView toTeacherView(Quiz quiz) {
        List<Question> questions =
                questionRepository.findByQuizIdOrderBySortOrderAscIdAsc(quiz.getId());
        Map<Long, List<QuestionOption>> optionsByQuestion = new HashMap<>();
        if (!questions.isEmpty()) {
            List<Long> questionIds = questions.stream().map(Question::getId).toList();
            for (QuestionOption option
                    : optionRepository.findByQuestionIdInOrderByQuestionIdAscSortOrderAscIdAsc(questionIds)) {
                optionsByQuestion.computeIfAbsent(option.getQuestionId(), key -> new ArrayList<>())
                        .add(option);
            }
        }
        List<QuizResponses.TeacherQuestionView> result = new ArrayList<>();
        for (Question question : questions) {
            List<QuestionOption> options =
                    optionsByQuestion.getOrDefault(question.getId(), List.of());
            List<QuizResponses.OptionView> optionViews = new ArrayList<>();
            List<String> correctOptionIds = new ArrayList<>();
            for (QuestionOption option : options) {
                optionViews.add(new QuizResponses.OptionView(option.getOptionId(), option.getText()));
                if (option.isCorrect()) {
                    correctOptionIds.add(option.getOptionId());
                }
            }
            result.add(new QuizResponses.TeacherQuestionView(
                    question.getId(),
                    question.getType(),
                    question.getStem(),
                    question.getExplanation(),
                    question.getScore(),
                    optionViews,
                    correctOptionIds,
                    question.getCorrectBoolean()
            ));
        }
        return new QuizResponses.TeacherQuizView(
                quiz.getId(),
                quiz.getCourseId(),
                quiz.getChapterId(),
                quiz.getOpenAt(),
                quiz.getCloseAt(),
                result
        );
    }

    private List<NormalizedQuestion> normalizeQuestions(
            List<QuizRequests.QuestionInput> questions
    ) {
        if (questions == null || questions.isEmpty()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "questions: must not be empty");
        }
        if (questions.size() > MAX_QUESTIONS) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "questions: must be at most " + MAX_QUESTIONS
            );
        }
        List<NormalizedQuestion> normalized = new ArrayList<>();
        for (int index = 0; index < questions.size(); index++) {
            normalized.add(normalizeQuestion(questions.get(index), index));
        }
        return normalized;
    }

    private NormalizedQuestion normalizeQuestion(QuizRequests.QuestionInput input, int index) {
        String prefix = "questions[" + index + "]";
        if (input == null || input.type() == null) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    prefix + ".type: must be SINGLE or TRUE_FALSE"
            );
        }
        String stem = requireText(input.stem(), prefix + ".stem", 2000);
        String explanation = optionalText(input.explanation(), prefix + ".explanation", 4000);
        BigDecimal score = validateScore(input.score(), prefix + ".score");
        if (input.type() == QuestionType.SINGLE) {
            if (input.correctBoolean() != null) {
                throw new BusinessException(
                        ErrorCode.VALIDATION_ERROR,
                        prefix + ".correctBoolean: must be omitted for SINGLE"
                );
            }
            List<QuizRequests.OptionInput> rawOptions = input.options();
            if (rawOptions == null || rawOptions.size() < 2) {
                throw new BusinessException(
                        ErrorCode.VALIDATION_ERROR,
                        prefix + ".options: SINGLE requires at least 2 options"
                );
            }
            if (rawOptions.size() > MAX_OPTIONS) {
                throw new BusinessException(
                        ErrorCode.VALIDATION_ERROR,
                        prefix + ".options: must be at most " + MAX_OPTIONS
                );
            }
            List<NormalizedOption> options = new ArrayList<>();
            Set<String> optionIds = new HashSet<>();
            for (int optionIndex = 0; optionIndex < rawOptions.size(); optionIndex++) {
                QuizRequests.OptionInput raw = rawOptions.get(optionIndex);
                if (raw == null) {
                    throw new BusinessException(
                            ErrorCode.VALIDATION_ERROR,
                            prefix + ".options[" + optionIndex + "]: is required"
                    );
                }
                String optionId = raw.optionId() == null || raw.optionId().isBlank()
                        ? UUID.randomUUID().toString()
                        : requireText(
                                raw.optionId(),
                                prefix + ".options[" + optionIndex + "].optionId",
                                64
                        );
                if (!optionIds.add(optionId)) {
                    throw new BusinessException(
                            ErrorCode.VALIDATION_ERROR,
                            prefix + ".optionId: duplicate optionId " + optionId
                    );
                }
                String text = requireText(
                        raw.text(),
                        prefix + ".options[" + optionIndex + "].text",
                        1000
                );
                options.add(new NormalizedOption(optionId, text));
            }
            List<String> correctOptionIds = input.correctOptionIds();
            if (correctOptionIds == null || correctOptionIds.size() != 1) {
                throw new BusinessException(
                        ErrorCode.VALIDATION_ERROR,
                        prefix + ".correctOptionIds: SINGLE requires exactly one correct option"
                );
            }
            String correct = correctOptionIds.get(0) == null ? "" : correctOptionIds.get(0).trim();
            if (!optionIds.contains(correct)) {
                throw new BusinessException(
                        ErrorCode.VALIDATION_ERROR,
                        prefix + ".correctOptionIds: must reference an option of this question"
                );
            }
            return new NormalizedQuestion(
                    QuestionType.SINGLE,
                    stem,
                    explanation,
                    score,
                    null,
                    options,
                    List.of(correct)
            );
        }
        if (input.options() != null && !input.options().isEmpty()) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    prefix + ".options: must be empty for TRUE_FALSE"
            );
        }
        if (input.correctOptionIds() != null && !input.correctOptionIds().isEmpty()) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    prefix + ".correctOptionIds: must be empty for TRUE_FALSE"
            );
        }
        if (input.correctBoolean() == null) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    prefix + ".correctBoolean: is required for TRUE_FALSE"
            );
        }
        return new NormalizedQuestion(
                QuestionType.TRUE_FALSE,
                stem,
                explanation,
                score,
                input.correctBoolean(),
                List.of(),
                List.of()
        );
    }

    private BigDecimal validateScore(BigDecimal score, String field) {
        if (score == null || score.signum() <= 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, field + ": must be positive");
        }
        if (score.scale() > 2) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    field + ": must have at most 2 decimal places"
            );
        }
        if (score.compareTo(MAX_SCORE) > 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, field + ": must be <= 9999.99");
        }
        return score.setScale(2);
    }

    private String requireText(String value, String field, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, field + ": must not be blank");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    field + ": must be at most " + maxLength + " characters"
            );
        }
        return trimmed;
    }

    private String optionalText(String value, String field, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    field + ": must be at most " + maxLength + " characters"
            );
        }
        return trimmed;
    }

    private User currentUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "User not found"));
    }

    private Course requireOwnedCourse(Long ownerId, Long courseId) {
        if (courseId == null || courseId <= 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "courseId: must be positive");
        }
        return courseRepository.findByIdAndOwnerId(courseId, ownerId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
    }

    private Chapter requireChapter(Long courseId, Long chapterId) {
        if (chapterId == null || chapterId <= 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "chapterId: must be positive");
        }
        return chapterRepository.findByIdAndCourseId(chapterId, courseId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Chapter not found"));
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

    private record NormalizedOption(String optionId, String text) {
    }

    private record NormalizedQuestion(
            QuestionType type,
            String stem,
            String explanation,
            BigDecimal score,
            Boolean correctBoolean,
            List<NormalizedOption> options,
            List<String> correctOptionIds
    ) {
    }
}
