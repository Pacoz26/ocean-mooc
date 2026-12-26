package com.oceanmooc.backend.course;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.oceanmooc.backend.common.BusinessException;
import com.oceanmooc.backend.common.ErrorCode;
import com.oceanmooc.backend.course.dto.CompletenessResponse;
import com.oceanmooc.backend.quiz.Question;
import com.oceanmooc.backend.quiz.QuestionOption;
import com.oceanmooc.backend.quiz.QuestionOptionRepository;
import com.oceanmooc.backend.quiz.QuestionRepository;
import com.oceanmooc.backend.quiz.QuestionType;
import com.oceanmooc.backend.quiz.Quiz;
import com.oceanmooc.backend.quiz.QuizRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CourseCompletenessService {

    private final CategoryRepository categoryRepository;
    private final ChapterRepository chapterRepository;
    private final VideoRepository videoRepository;
    private final AttachmentRepository attachmentRepository;
    private final QuizRepository quizRepository;
    private final QuestionRepository questionRepository;
    private final QuestionOptionRepository questionOptionRepository;

    @Transactional(readOnly = true)
    public CompletenessResponse validate(Course course) {
        List<CompletenessResponse.Error> errors = new ArrayList<>();

        if (course.getCourseName() == null || course.getCourseName().isBlank()) {
            errors.add(new CompletenessResponse.Error("COURSE_NAME_REQUIRED", "Course name is required"));
        }
        if (course.getDescription() == null || course.getDescription().isBlank()) {
            errors.add(new CompletenessResponse.Error("DESCRIPTION_REQUIRED", "Description is required"));
        }
        if (course.getCoverUrl() == null || course.getCoverUrl().isBlank()) {
            errors.add(new CompletenessResponse.Error("COVER_URL_REQUIRED", "Cover URL is required"));
        }
        Category category = course.getCategoryId() == null
                ? null
                : categoryRepository.findById(course.getCategoryId()).orElse(null);
        if (category == null) {
            errors.add(new CompletenessResponse.Error("CATEGORY_REQUIRED", "Enabled category is required"));
        } else if (!category.isEnabled()) {
            errors.add(new CompletenessResponse.Error("CATEGORY_DISABLED", "Category is disabled"));
        }

        List<Chapter> chapters = chapterRepository.findByCourseIdOrderBySortOrderAscIdAsc(course.getId());
        if (chapters.isEmpty()) {
            errors.add(new CompletenessResponse.Error("CHAPTER_REQUIRED", "At least one chapter is required"));
            return new CompletenessResponse(false, errors);
        }
        List<Long> chapterIds = chapters.stream().map(Chapter::getId).toList();
        List<Video> videos = videoRepository
                .findByChapterIdInOrderByChapterIdAscSortOrderAscIdAsc(chapterIds);
        if (videos.isEmpty()) {
            errors.add(new CompletenessResponse.Error("VIDEO_REQUIRED", "At least one valid video is required"));
        }
        for (Video video : videos) {
            if (video.getDurationSeconds() == null || video.getDurationSeconds() <= 0) {
                errors.add(new CompletenessResponse.Error(
                        "VIDEO_DURATION_INVALID",
                        "Video " + video.getId() + " duration must be positive"
                ));
            }
            if (video.getResourceStatus() != ResourceStatus.VALID) {
                errors.add(new CompletenessResponse.Error(
                        "VIDEO_NOT_VALID",
                        "Video " + video.getId() + " has not been confirmed valid"
                ));
            }
        }
        List<Attachment> attachments = attachmentRepository
                .findByChapterIdInOrderByChapterIdAscSortOrderAscIdAsc(chapterIds);
        for (Attachment attachment : attachments) {
            if (attachment.getResourceStatus() != ResourceStatus.VALID) {
                errors.add(new CompletenessResponse.Error(
                        "ATTACHMENT_NOT_VALID",
                        "Attachment " + attachment.getId() + " has not been confirmed valid"
                ));
            }
        }
        validateQuizzes(course, chapters, errors);
        return new CompletenessResponse(errors.isEmpty(), errors);
    }

    private void validateQuizzes(
            Course course,
            List<Chapter> chapters,
            List<CompletenessResponse.Error> errors
    ) {
        List<Quiz> quizzes = quizRepository.findByCourseId(course.getId());
        Map<Long, Quiz> quizByChapter = new HashMap<>();
        for (Quiz quiz : quizzes) {
            quizByChapter.put(quiz.getChapterId(), quiz);
        }
        for (Chapter chapter : chapters) {
            if (!quizByChapter.containsKey(chapter.getId())) {
                errors.add(new CompletenessResponse.Error(
                        "QUIZ_REQUIRED",
                        "Chapter " + chapter.getId() + " requires a quiz with at least one question"
                ));
            }
        }
        if (quizzes.isEmpty()) {
            return;
        }
        Map<Long, List<Question>> questionsByQuiz = new HashMap<>();
        Map<Long, List<QuestionOption>> optionsByQuestion = new HashMap<>();
        List<Long> allQuestionIds = new ArrayList<>();
        for (Quiz quiz : quizzes) {
            List<Question> questions =
                    questionRepository.findByQuizIdOrderBySortOrderAscIdAsc(quiz.getId());
            questionsByQuiz.put(quiz.getId(), questions);
            for (Question question : questions) {
                allQuestionIds.add(question.getId());
            }
        }
        if (!allQuestionIds.isEmpty()) {
            for (QuestionOption option
                    : questionOptionRepository
                    .findByQuestionIdInOrderByQuestionIdAscSortOrderAscIdAsc(allQuestionIds)) {
                optionsByQuestion.computeIfAbsent(option.getQuestionId(), key -> new ArrayList<>())
                        .add(option);
            }
        }
        for (Quiz quiz : quizzes) {
            if (quiz.getOpenAt() != null
                    && quiz.getCloseAt() != null
                    && !quiz.getOpenAt().isBefore(quiz.getCloseAt())) {
                errors.add(new CompletenessResponse.Error(
                        "QUIZ_TIME_INVALID",
                        "Quiz " + quiz.getId() + " openAt must be earlier than closeAt"
                ));
            }
            List<Question> questions = questionsByQuiz.getOrDefault(quiz.getId(), List.of());
            if (questions.isEmpty()) {
                errors.add(new CompletenessResponse.Error(
                        "QUIZ_EMPTY",
                        "Quiz " + quiz.getId() + " must contain at least one question"
                ));
                continue;
            }
            for (Question question : questions) {
                if (question.getType() == null) {
                    errors.add(new CompletenessResponse.Error(
                            "QUIZ_QUESTION_INVALID",
                            "Question " + question.getId() + " type is invalid"
                    ));
                    continue;
                }
                if (question.getScore() == null || question.getScore().signum() <= 0) {
                    errors.add(new CompletenessResponse.Error(
                            "QUIZ_SCORE_INVALID",
                            "Question " + question.getId() + " score must be positive"
                    ));
                }
                if (question.getType() == QuestionType.SINGLE) {
                    List<QuestionOption> options =
                            optionsByQuestion.getOrDefault(question.getId(), List.of());
                    if (options.size() < 2) {
                        errors.add(new CompletenessResponse.Error(
                                "QUIZ_OPTIONS_INVALID",
                                "Question " + question.getId() + " requires at least 2 options"
                        ));
                    } else if (options.stream().filter(QuestionOption::isCorrect).count() != 1) {
                        errors.add(new CompletenessResponse.Error(
                                "QUIZ_ANSWER_INVALID",
                                "Question " + question.getId() + " requires exactly one correct option"
                        ));
                    }
                } else if (question.getCorrectBoolean() == null) {
                    errors.add(new CompletenessResponse.Error(
                            "QUIZ_ANSWER_INVALID",
                            "Question " + question.getId() + " requires correctBoolean"
                    ));
                }
            }
        }
    }

    /**
     * Reusable gate for the C1 submit endpoint: incomplete courses are rejected
     * with the full list of missing conditions.
     */
    @Transactional(readOnly = true)
    public CompletenessResponse requireComplete(Course course) {
        CompletenessResponse result = validate(course);
        if (!result.complete()) {
            String codes = result.errors().stream()
                    .map(CompletenessResponse.Error::code)
                    .collect(Collectors.joining(","));
            throw new BusinessException(
                    ErrorCode.COURSE_STATE_CONFLICT,
                    "Course is not ready for submission: " + codes
            );
        }
        return result;
    }
}
