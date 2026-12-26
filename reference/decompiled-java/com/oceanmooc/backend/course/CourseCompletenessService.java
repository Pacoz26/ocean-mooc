package com.oceanmooc.backend.course;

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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.Generated;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CourseCompletenessService {
   private final CategoryRepository categoryRepository;
   private final ChapterRepository chapterRepository;
   private final VideoRepository videoRepository;
   private final AttachmentRepository attachmentRepository;
   private final QuizRepository quizRepository;
   private final QuestionRepository questionRepository;
   private final QuestionOptionRepository questionOptionRepository;

   @Transactional(
      readOnly = true
   )
   public CompletenessResponse validate(Course course) {
      List<CompletenessResponse.Error> errors = new ArrayList();
      if (course.getCourseName() == null || course.getCourseName().isBlank()) {
         errors.add(new CompletenessResponse.Error("COURSE_NAME_REQUIRED", "Course name is required"));
      }

      if (course.getDescription() == null || course.getDescription().isBlank()) {
         errors.add(new CompletenessResponse.Error("DESCRIPTION_REQUIRED", "Description is required"));
      }

      if (course.getCoverUrl() == null || course.getCoverUrl().isBlank()) {
         errors.add(new CompletenessResponse.Error("COVER_URL_REQUIRED", "Cover URL is required"));
      }

      Category category = course.getCategoryId() == null ? null : (Category)this.categoryRepository.findById(course.getCategoryId()).orElse((Object)null);
      if (category == null) {
         errors.add(new CompletenessResponse.Error("CATEGORY_REQUIRED", "Enabled category is required"));
      } else if (!category.isEnabled()) {
         errors.add(new CompletenessResponse.Error("CATEGORY_DISABLED", "Category is disabled"));
      }

      List<Chapter> chapters = this.chapterRepository.findByCourseIdOrderBySortOrderAscIdAsc(course.getId());
      if (chapters.isEmpty()) {
         errors.add(new CompletenessResponse.Error("CHAPTER_REQUIRED", "At least one chapter is required"));
         return new CompletenessResponse(false, errors);
      } else {
         List<Long> chapterIds = chapters.stream().map(Chapter::getId).toList();
         List<Video> videos = this.videoRepository.findByChapterIdInOrderByChapterIdAscSortOrderAscIdAsc(chapterIds);
         if (videos.isEmpty()) {
            errors.add(new CompletenessResponse.Error("VIDEO_REQUIRED", "At least one valid video is required"));
         }

         for(Video video : videos) {
            if (video.getDurationSeconds() == null || video.getDurationSeconds() <= 0) {
               errors.add(new CompletenessResponse.Error("VIDEO_DURATION_INVALID", "Video " + video.getId() + " duration must be positive"));
            }

            if (video.getResourceStatus() != ResourceStatus.VALID) {
               errors.add(new CompletenessResponse.Error("VIDEO_NOT_VALID", "Video " + video.getId() + " has not been confirmed valid"));
            }
         }

         for(Attachment attachment : this.attachmentRepository.findByChapterIdInOrderByChapterIdAscSortOrderAscIdAsc(chapterIds)) {
            if (attachment.getResourceStatus() != ResourceStatus.VALID) {
               errors.add(new CompletenessResponse.Error("ATTACHMENT_NOT_VALID", "Attachment " + attachment.getId() + " has not been confirmed valid"));
            }
         }

         this.validateQuizzes(course, errors);
         return new CompletenessResponse(errors.isEmpty(), errors);
      }
   }

   private void validateQuizzes(Course course, List<CompletenessResponse.Error> errors) {
      List<Quiz> quizzes = this.quizRepository.findByCourseId(course.getId());
      if (!quizzes.isEmpty()) {
         Map<Long, List<Question>> questionsByQuiz = new HashMap();
         Map<Long, List<QuestionOption>> optionsByQuestion = new HashMap();
         List<Long> allQuestionIds = new ArrayList();

         for(Quiz quiz : quizzes) {
            List<Question> questions = this.questionRepository.findByQuizIdOrderBySortOrderAscIdAsc(quiz.getId());
            questionsByQuiz.put(quiz.getId(), questions);

            for(Question question : questions) {
               allQuestionIds.add(question.getId());
            }
         }

         if (!allQuestionIds.isEmpty()) {
            for(QuestionOption option : this.questionOptionRepository.findByQuestionIdInOrderByQuestionIdAscSortOrderAscIdAsc(allQuestionIds)) {
               ((List)optionsByQuestion.computeIfAbsent(option.getQuestionId(), (key) -> new ArrayList())).add(option);
            }
         }

         for(Quiz quiz : quizzes) {
            if (quiz.getOpenAt() != null && quiz.getCloseAt() != null && !quiz.getOpenAt().isBefore(quiz.getCloseAt())) {
               errors.add(new CompletenessResponse.Error("QUIZ_TIME_INVALID", "Quiz " + quiz.getId() + " openAt must be earlier than closeAt"));
            }

            List<Question> questions = (List)questionsByQuiz.getOrDefault(quiz.getId(), List.of());
            if (questions.isEmpty()) {
               errors.add(new CompletenessResponse.Error("QUIZ_EMPTY", "Quiz " + quiz.getId() + " must contain at least one question"));
            } else {
               for(Question question : questions) {
                  if (question.getType() == null) {
                     errors.add(new CompletenessResponse.Error("QUIZ_QUESTION_INVALID", "Question " + question.getId() + " type is invalid"));
                  } else {
                     if (question.getScore() == null || question.getScore().signum() <= 0) {
                        errors.add(new CompletenessResponse.Error("QUIZ_SCORE_INVALID", "Question " + question.getId() + " score must be positive"));
                     }

                     if (question.getType() == QuestionType.SINGLE) {
                        List<QuestionOption> options = (List)optionsByQuestion.getOrDefault(question.getId(), List.of());
                        if (options.size() < 2) {
                           errors.add(new CompletenessResponse.Error("QUIZ_OPTIONS_INVALID", "Question " + question.getId() + " requires at least 2 options"));
                        } else if (options.stream().filter(QuestionOption::isCorrect).count() != 1L) {
                           errors.add(new CompletenessResponse.Error("QUIZ_ANSWER_INVALID", "Question " + question.getId() + " requires exactly one correct option"));
                        }
                     } else if (question.getCorrectBoolean() == null) {
                        errors.add(new CompletenessResponse.Error("QUIZ_ANSWER_INVALID", "Question " + question.getId() + " requires correctBoolean"));
                     }
                  }
               }
            }
         }

      }
   }

   @Transactional(
      readOnly = true
   )
   public CompletenessResponse requireComplete(Course course) {
      CompletenessResponse result = this.validate(course);
      if (!result.complete()) {
         String codes = (String)result.errors().stream().map(CompletenessResponse.Error::code).collect(Collectors.joining(","));
         throw new BusinessException(ErrorCode.COURSE_STATE_CONFLICT, "Course is not ready for submission: " + codes);
      } else {
         return result;
      }
   }

   @Generated
   public CourseCompletenessService(final CategoryRepository categoryRepository, final ChapterRepository chapterRepository, final VideoRepository videoRepository, final AttachmentRepository attachmentRepository, final QuizRepository quizRepository, final QuestionRepository questionRepository, final QuestionOptionRepository questionOptionRepository) {
      this.categoryRepository = categoryRepository;
      this.chapterRepository = chapterRepository;
      this.videoRepository = videoRepository;
      this.attachmentRepository = attachmentRepository;
      this.quizRepository = quizRepository;
      this.questionRepository = questionRepository;
      this.questionOptionRepository = questionOptionRepository;
   }
}
