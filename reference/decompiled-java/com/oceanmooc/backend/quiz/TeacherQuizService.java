package com.oceanmooc.backend.quiz;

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
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import lombok.Generated;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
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

   @Transactional(
      readOnly = true
   )
   public QuizResponses.TeacherQuizView getQuiz(String username, Long courseId, Long chapterId) {
      User owner = this.currentUser(username);
      this.requireOwnedCourse(owner.getId(), courseId);
      this.requireChapter(courseId, chapterId);
      Quiz quiz = (Quiz)this.quizRepository.findByChapterIdAndCourseId(chapterId, courseId).orElse((Object)null);
      return quiz == null ? null : this.toTeacherView(quiz);
   }

   @Transactional
   public QuizResponses.TeacherQuizView saveQuiz(String username, Long courseId, Long chapterId, QuizRequests.QuizSave request) {
      User owner = this.currentUser(username);
      Course course = (Course)this.courseRepository.findByIdAndOwnerIdForUpdate(courseId, owner.getId()).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
      if (course.getStatus() == CourseStatus.DRAFT && !course.isEverPublished()) {
         this.requireChapter(courseId, chapterId);
         if (request == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "request body is required");
         } else if (request.openAt() != null && request.closeAt() != null && !request.openAt().isBefore(request.closeAt())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "openAt: must be earlier than closeAt");
         } else {
            List<NormalizedQuestion> normalized = this.normalizeQuestions(request.questions());
            Instant now = Instant.now(this.clock).truncatedTo(ChronoUnit.MICROS);
            Quiz quiz = (Quiz)this.quizRepository.findByChapterIdAndCourseId(chapterId, courseId).orElse((Object)null);
            if (quiz == null) {
               quiz = (Quiz)this.quizRepository.saveAndFlush(Quiz.builder().courseId(courseId).chapterId(chapterId).openAt(request.openAt()).closeAt(request.closeAt()).createdAt(now).updatedAt(now).build());
            } else {
               List<Question> oldQuestions = this.questionRepository.findByQuizIdOrderBySortOrderAscIdAsc(quiz.getId());
               if (!oldQuestions.isEmpty()) {
                  List<Long> questionIds = oldQuestions.stream().map(Question::getId).toList();
                  List<QuestionOption> oldOptions = this.optionRepository.findByQuestionIdInOrderByQuestionIdAscSortOrderAscIdAsc(questionIds);
                  this.optionRepository.deleteAll(oldOptions);
                  this.optionRepository.flush();
                  this.questionRepository.deleteAll(oldQuestions);
                  this.questionRepository.flush();
               }

               quiz.setOpenAt(request.openAt());
               quiz.setCloseAt(request.closeAt());
               quiz.setUpdatedAt(now);
               this.quizRepository.saveAndFlush(quiz);
            }

            for(int index = 0; index < normalized.size(); ++index) {
               NormalizedQuestion item = (NormalizedQuestion)normalized.get(index);
               Question saved = (Question)this.questionRepository.saveAndFlush(Question.builder().quizId(quiz.getId()).type(item.type()).stem(item.stem()).explanation(item.explanation()).score(item.score()).correctBoolean(item.correctBoolean()).sortOrder(index).createdAt(now).updatedAt(now).build());
               List<QuestionOption> options = new ArrayList();

               for(int optionIndex = 0; optionIndex < item.options().size(); ++optionIndex) {
                  NormalizedOption option = (NormalizedOption)item.options().get(optionIndex);
                  options.add(QuestionOption.builder().questionId(saved.getId()).optionId(option.optionId()).text(option.text()).correct(item.correctOptionIds().contains(option.optionId())).sortOrder(optionIndex).build());
               }

               if (!options.isEmpty()) {
                  this.optionRepository.saveAllAndFlush(options);
               }
            }

            return this.toTeacherView(quiz);
         }
      } else {
         throw new BusinessException(ErrorCode.COURSE_STATE_CONFLICT, "Quiz can only be edited while the course is a never-published draft");
      }
   }

   @Transactional(
      readOnly = true
   )
   public PageResponse<QuizResponses.SubmissionSummary> listSubmissions(String username, Long courseId, Long chapterId, Long quizId, Long studentId, int page, int size) {
      User owner = this.currentUser(username);
      this.requireOwnedCourse(owner.getId(), courseId);
      this.validatePage(page, size);
      this.validateOptionalPositive(chapterId, "chapterId");
      this.validateOptionalPositive(quizId, "quizId");
      this.validateOptionalPositive(studentId, "studentId");
      if (chapterId != null) {
         this.requireChapter(courseId, chapterId);
      }

      if (quizId != null && this.quizRepository.findByIdAndCourseId(quizId, courseId).isEmpty()) {
         throw new BusinessException(ErrorCode.NOT_FOUND, "Quiz not found");
      } else {
         Pageable pageable = PageRequest.of(page, size);
         Page<QuizSubmission> result = this.submissionRepository.searchForCourse(courseId, chapterId, quizId, studentId, pageable);
         Stream var10000 = result.getContent().stream();
         QuizResultAssembler var10001 = this.resultAssembler;
         Objects.requireNonNull(var10001);
         List<QuizResponses.SubmissionSummary> items = var10000.map(var10001::summarize).toList();
         return PageResponse.<QuizResponses.SubmissionSummary>of(items, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
      }
   }

   @Transactional(
      readOnly = true
   )
   public QuizResponses.SubmissionResult getSubmissionDetail(String username, Long courseId, Long submissionId) {
      User owner = this.currentUser(username);
      this.requireOwnedCourse(owner.getId(), courseId);
      if (submissionId != null && submissionId > 0L) {
         QuizSubmission submission = (QuizSubmission)this.submissionRepository.findByIdAndCourseId(submissionId, courseId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Submission not found"));
         return this.resultAssembler.assemble(submission);
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "submissionId: must be positive");
      }
   }

   private QuizResponses.TeacherQuizView toTeacherView(Quiz quiz) {
      List<Question> questions = this.questionRepository.findByQuizIdOrderBySortOrderAscIdAsc(quiz.getId());
      Map<Long, List<QuestionOption>> optionsByQuestion = new HashMap();
      if (!questions.isEmpty()) {
         List<Long> questionIds = questions.stream().map(Question::getId).toList();

         for(QuestionOption option : this.optionRepository.findByQuestionIdInOrderByQuestionIdAscSortOrderAscIdAsc(questionIds)) {
            ((List)optionsByQuestion.computeIfAbsent(option.getQuestionId(), (key) -> new ArrayList())).add(option);
         }
      }

      List<QuizResponses.TeacherQuestionView> result = new ArrayList();

      for(Question question : questions) {
         List<QuestionOption> options = (List)optionsByQuestion.getOrDefault(question.getId(), List.of());
         List<QuizResponses.OptionView> optionViews = new ArrayList();
         List<String> correctOptionIds = new ArrayList();

         for(QuestionOption option : options) {
            optionViews.add(new QuizResponses.OptionView(option.getOptionId(), option.getText()));
            if (option.isCorrect()) {
               correctOptionIds.add(option.getOptionId());
            }
         }

         result.add(new QuizResponses.TeacherQuestionView(question.getId(), question.getType(), question.getStem(), question.getExplanation(), question.getScore(), optionViews, correctOptionIds, question.getCorrectBoolean()));
      }

      return new QuizResponses.TeacherQuizView(quiz.getId(), quiz.getCourseId(), quiz.getChapterId(), quiz.getOpenAt(), quiz.getCloseAt(), result);
   }

   private List<NormalizedQuestion> normalizeQuestions(List<QuizRequests.QuestionInput> questions) {
      if (questions != null && !questions.isEmpty()) {
         if (questions.size() > 100) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "questions: must be at most 100");
         } else {
            List<NormalizedQuestion> normalized = new ArrayList();

            for(int index = 0; index < questions.size(); ++index) {
               normalized.add(this.normalizeQuestion((QuizRequests.QuestionInput)questions.get(index), index));
            }

            return normalized;
         }
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "questions: must not be empty");
      }
   }

   private NormalizedQuestion normalizeQuestion(QuizRequests.QuestionInput input, int index) {
      String prefix = "questions[" + index + "]";
      if (input != null && input.type() != null) {
         String stem = this.requireText(input.stem(), prefix + ".stem", 2000);
         String explanation = this.optionalText(input.explanation(), prefix + ".explanation", 4000);
         BigDecimal score = this.validateScore(input.score(), prefix + ".score");
         if (input.type() == QuestionType.SINGLE) {
            if (input.correctBoolean() != null) {
               throw new BusinessException(ErrorCode.VALIDATION_ERROR, prefix + ".correctBoolean: must be omitted for SINGLE");
            } else {
               List<QuizRequests.OptionInput> rawOptions = input.options();
               if (rawOptions != null && rawOptions.size() >= 2) {
                  if (rawOptions.size() > 20) {
                     throw new BusinessException(ErrorCode.VALIDATION_ERROR, prefix + ".options: must be at most 20");
                  } else {
                     List<NormalizedOption> options = new ArrayList();
                     Set<String> optionIds = new HashSet();

                     for(int optionIndex = 0; optionIndex < rawOptions.size(); ++optionIndex) {
                        QuizRequests.OptionInput raw = (QuizRequests.OptionInput)rawOptions.get(optionIndex);
                        if (raw == null) {
                           throw new BusinessException(ErrorCode.VALIDATION_ERROR, prefix + ".options[" + optionIndex + "]: is required");
                        }

                        String optionId = raw.optionId() != null && !raw.optionId().isBlank() ? this.requireText(raw.optionId(), prefix + ".options[" + optionIndex + "].optionId", 64) : UUID.randomUUID().toString();
                        if (!optionIds.add(optionId)) {
                           throw new BusinessException(ErrorCode.VALIDATION_ERROR, prefix + ".optionId: duplicate optionId " + optionId);
                        }

                        String text = this.requireText(raw.text(), prefix + ".options[" + optionIndex + "].text", 1000);
                        options.add(new NormalizedOption(optionId, text));
                     }

                     List<String> correctOptionIds = input.correctOptionIds();
                     if (correctOptionIds != null && correctOptionIds.size() == 1) {
                        String correct = correctOptionIds.get(0) == null ? "" : ((String)correctOptionIds.get(0)).trim();
                        if (!optionIds.contains(correct)) {
                           throw new BusinessException(ErrorCode.VALIDATION_ERROR, prefix + ".correctOptionIds: must reference an option of this question");
                        } else {
                           return new NormalizedQuestion(QuestionType.SINGLE, stem, explanation, score, (Boolean)null, options, List.of(correct));
                        }
                     } else {
                        throw new BusinessException(ErrorCode.VALIDATION_ERROR, prefix + ".correctOptionIds: SINGLE requires exactly one correct option");
                     }
                  }
               } else {
                  throw new BusinessException(ErrorCode.VALIDATION_ERROR, prefix + ".options: SINGLE requires at least 2 options");
               }
            }
         } else if (input.options() != null && !input.options().isEmpty()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, prefix + ".options: must be empty for TRUE_FALSE");
         } else if (input.correctOptionIds() != null && !input.correctOptionIds().isEmpty()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, prefix + ".correctOptionIds: must be empty for TRUE_FALSE");
         } else if (input.correctBoolean() == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, prefix + ".correctBoolean: is required for TRUE_FALSE");
         } else {
            return new NormalizedQuestion(QuestionType.TRUE_FALSE, stem, explanation, score, input.correctBoolean(), List.of(), List.of());
         }
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, prefix + ".type: must be SINGLE or TRUE_FALSE");
      }
   }

   private BigDecimal validateScore(BigDecimal score, String field) {
      if (score != null && score.signum() > 0) {
         if (score.scale() > 2) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, field + ": must have at most 2 decimal places");
         } else if (score.compareTo(MAX_SCORE) > 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, field + ": must be <= 9999.99");
         } else {
            return score.setScale(2);
         }
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, field + ": must be positive");
      }
   }

   private String requireText(String value, String field, int maxLength) {
      if (value != null && !value.isBlank()) {
         String trimmed = value.trim();
         if (trimmed.length() > maxLength) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, field + ": must be at most " + maxLength + " characters");
         } else {
            return trimmed;
         }
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, field + ": must not be blank");
      }
   }

   private String optionalText(String value, String field, int maxLength) {
      if (value != null && !value.isBlank()) {
         String trimmed = value.trim();
         if (trimmed.length() > maxLength) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, field + ": must be at most " + maxLength + " characters");
         } else {
            return trimmed;
         }
      } else {
         return null;
      }
   }

   private User currentUser(String username) {
      return (User)this.userRepository.findByUsername(username).orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "User not found"));
   }

   private Course requireOwnedCourse(Long ownerId, Long courseId) {
      if (courseId != null && courseId > 0L) {
         return (Course)this.courseRepository.findByIdAndOwnerId(courseId, ownerId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "courseId: must be positive");
      }
   }

   private Chapter requireChapter(Long courseId, Long chapterId) {
      if (chapterId != null && chapterId > 0L) {
         return (Chapter)this.chapterRepository.findByIdAndCourseId(chapterId, courseId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Chapter not found"));
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "chapterId: must be positive");
      }
   }

   private void validatePage(int page, int size) {
      if (page < 0) {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "page: must be >= 0");
      } else if (size < 1 || size > 100) {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "size: must be between 1 and 100");
      }
   }

   private void validateOptionalPositive(Long value, String field) {
      if (value != null && value <= 0L) {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, field + ": must be positive");
      }
   }

   @Generated
   public TeacherQuizService(final Clock clock, final UserRepository userRepository, final CourseRepository courseRepository, final ChapterRepository chapterRepository, final QuizRepository quizRepository, final QuestionRepository questionRepository, final QuestionOptionRepository optionRepository, final QuizSubmissionRepository submissionRepository, final QuizResultAssembler resultAssembler) {
      this.clock = clock;
      this.userRepository = userRepository;
      this.courseRepository = courseRepository;
      this.chapterRepository = chapterRepository;
      this.quizRepository = quizRepository;
      this.questionRepository = questionRepository;
      this.optionRepository = optionRepository;
      this.submissionRepository = submissionRepository;
      this.resultAssembler = resultAssembler;
   }

   private static record NormalizedOption(String optionId, String text) {
   }

   private static record NormalizedQuestion(QuestionType type, String stem, String explanation, BigDecimal score, Boolean correctBoolean, List<NormalizedOption> options, List<String> correctOptionIds) {
   }
}
