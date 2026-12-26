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
import com.oceanmooc.backend.student.EnrollmentRepository;
import com.oceanmooc.backend.user.User;
import com.oceanmooc.backend.user.UserRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;
import lombok.Generated;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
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

   @Transactional(
      readOnly = true
   )
   public QuizResponses.StudentQuizView getQuiz(String username, Long quizId) {
      User student = this.currentUser(username);
      this.validateQuizId(quizId);
      Quiz quiz = (Quiz)this.quizRepository.findById(quizId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Quiz not found"));
      Course course = (Course)this.courseRepository.findById(quiz.getCourseId()).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
      if (course.getStatus() != CourseStatus.PUBLISHED) {
         throw new BusinessException(ErrorCode.QUIZ_STATE_CONFLICT, "Course is not available");
      } else {
         this.requireEnrollment(student.getId(), course.getId());
         Instant now = this.now();
         this.requireOpen(quiz, now);
         Chapter chapter = (Chapter)this.chapterRepository.findById(quiz.getChapterId()).orElse((Object)null);
         List<Question> questions = this.questionRepository.findByQuizIdOrderBySortOrderAscIdAsc(quiz.getId());
         Map<Long, List<QuestionOption>> optionsByQuestion = this.loadOptions(questions);
         List<QuizResponses.StudentQuestionView> questionViews = new ArrayList();

         for(Question question : questions) {
            List<QuizResponses.OptionView> options = new ArrayList();

            for(QuestionOption option : (List)optionsByQuestion.getOrDefault(question.getId(), List.of())) {
               options.add(new QuizResponses.OptionView(option.getOptionId(), option.getText()));
            }

            questionViews.add(new QuizResponses.StudentQuestionView(question.getId(), question.getType(), question.getStem(), question.getScore(), options));
         }

         return new QuizResponses.StudentQuizView(quiz.getId(), quiz.getCourseId(), quiz.getChapterId(), chapter == null ? null : chapter.getTitle(), course.getCourseName(), quiz.getOpenAt(), quiz.getCloseAt(), now, questionViews);
      }
   }

   @Transactional
   public QuizResponses.SubmissionResult submit(String username, Long quizId, QuizRequests.SubmissionCreate request) {
      User student = this.currentUser(username);
      this.validateQuizId(quizId);
      if (request == null) {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "request body is required");
      } else {
         String requestId = this.validateRequestId(request.requestId());
         if (request.answers() == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "answers: is required");
         } else {
            Map<Long, QuizDigest.NormalizedAnswer> normalizedAnswers = this.normalizeAnswers(request.answers());
            String digest = QuizDigest.submissionDigest(quizId, normalizedAnswers);
            this.userRepository.findByIdForUpdate(student.getId()).orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "User not found"));
            QuizSubmission existing = (QuizSubmission)this.submissionRepository.findByStudentIdAndRequestId(student.getId(), requestId).orElse((Object)null);
            if (existing != null) {
               if (!existing.getRequestDigest().equals(digest)) {
                  throw new BusinessException(ErrorCode.REQUEST_CONFLICT, "requestId already used with a different payload");
               } else {
                  return this.resultAssembler.assemble(existing);
               }
            } else {
               Quiz quiz = (Quiz)this.quizRepository.findById(quizId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Quiz not found"));
               Course course = (Course)this.courseRepository.findByIdForUpdate(quiz.getCourseId()).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
               if (course.getStatus() != CourseStatus.PUBLISHED) {
                  throw new BusinessException(ErrorCode.QUIZ_STATE_CONFLICT, "Course is not available");
               } else {
                  this.requireEnrollment(student.getId(), course.getId());
                  Instant now = this.now();
                  this.requireOpen(quiz, now);
                  List<Question> questions = this.questionRepository.findByQuizIdOrderBySortOrderAscIdAsc(quiz.getId());
                  if (questions.isEmpty()) {
                     throw new BusinessException(ErrorCode.QUIZ_STATE_CONFLICT, "Quiz has no questions");
                  } else {
                     Map<Long, List<QuestionOption>> optionsByQuestion = this.loadOptions(questions);
                     Map<Long, Question> questionById = new HashMap();

                     for(Question question : questions) {
                        questionById.put(question.getId(), question);
                     }

                     for(QuizDigest.NormalizedAnswer answer : normalizedAnswers.values()) {
                        Question question = (Question)questionById.get(answer.questionId());
                        if (question == null) {
                           throw new BusinessException(ErrorCode.VALIDATION_ERROR, "questionId does not belong to quiz: " + answer.questionId());
                        }

                        if (question.getType() == QuestionType.SINGLE) {
                           if (answer.selectedOptionId() == null) {
                              throw new BusinessException(ErrorCode.VALIDATION_ERROR, "SINGLE question requires selectedOptionId");
                           }

                           boolean belongs = ((List)optionsByQuestion.getOrDefault(question.getId(), List.of())).stream().anyMatch((optionx) -> optionx.getOptionId().equals(answer.selectedOptionId()));
                           if (!belongs) {
                              throw new BusinessException(ErrorCode.VALIDATION_ERROR, "selectedOptionId does not belong to question " + question.getId());
                           }
                        } else if (answer.booleanAnswer() == null) {
                           throw new BusinessException(ErrorCode.VALIDATION_ERROR, "TRUE_FALSE question requires booleanAnswer");
                        }
                     }

                     BigDecimal score = BigDecimal.ZERO.setScale(2);
                     BigDecimal maxScore = BigDecimal.ZERO.setScale(2);

                     for(Question question : questions) {
                        maxScore = maxScore.add(question.getScore());
                     }

                     QuizSubmission submission = (QuizSubmission)this.submissionRepository.saveAndFlush(QuizSubmission.builder().quizId(quiz.getId()).courseId(course.getId()).studentId(student.getId()).requestId(requestId).requestDigest(digest).score(BigDecimal.ZERO.setScale(2)).maxScore(maxScore).submittedAt(now).build());
                     BigDecimal earnedTotal = BigDecimal.ZERO.setScale(2);

                     for(int index = 0; index < questions.size(); ++index) {
                        Question question = (Question)questions.get(index);
                        QuizDigest.NormalizedAnswer answer = (QuizDigest.NormalizedAnswer)normalizedAnswers.get(question.getId());
                        List<QuestionOption> options = (List)optionsByQuestion.getOrDefault(question.getId(), List.of());
                        String correctOptionId = null;
                        Boolean correctBoolean = null;
                        String selectedOptionId = null;
                        Boolean booleanAnswer = null;
                        boolean correct;
                        if (question.getType() == QuestionType.SINGLE) {
                           correctOptionId = (String)options.stream().filter(QuestionOption::isCorrect).map(QuestionOption::getOptionId).findFirst().orElse((Object)null);
                           selectedOptionId = answer == null ? null : answer.selectedOptionId();
                           correct = selectedOptionId != null && Objects.equals(selectedOptionId, correctOptionId);
                        } else {
                           correctBoolean = question.getCorrectBoolean();
                           booleanAnswer = answer == null ? null : answer.booleanAnswer();
                           correct = booleanAnswer != null && Objects.equals(booleanAnswer, correctBoolean);
                        }

                        BigDecimal earned = correct ? question.getScore() : BigDecimal.ZERO.setScale(2);
                        earnedTotal = earnedTotal.add(earned);
                        SubmissionAnswer savedAnswer = (SubmissionAnswer)this.answerRepository.saveAndFlush(SubmissionAnswer.builder().submissionId(submission.getId()).questionId(question.getId()).questionType(question.getType()).stem(question.getStem()).explanation(question.getExplanation()).maxScore(question.getScore()).sortOrder(index).correctOptionId(correctOptionId).correctBoolean(correctBoolean).selectedOptionId(selectedOptionId).booleanAnswer(booleanAnswer).correct(correct).earnedScore(earned).build());
                        List<SubmissionAnswerOption> snapshots = new ArrayList();

                        for(int optionIndex = 0; optionIndex < options.size(); ++optionIndex) {
                           QuestionOption option = (QuestionOption)options.get(optionIndex);
                           snapshots.add(SubmissionAnswerOption.builder().submissionAnswerId(savedAnswer.getId()).optionId(option.getOptionId()).text(option.getText()).correct(option.isCorrect()).sortOrder(optionIndex).build());
                        }

                        if (!snapshots.isEmpty()) {
                           this.answerOptionRepository.saveAllAndFlush(snapshots);
                        }
                     }

                     submission.setScore(earnedTotal);
                     this.submissionRepository.saveAndFlush(submission);
                     return this.resultAssembler.assemble(submission);
                  }
               }
            }
         }
      }
   }

   @Transactional(
      readOnly = true
   )
   public PageResponse<QuizResponses.SubmissionSummary> listOwnSubmissions(String username, Long courseId, Long quizId, int page, int size) {
      User student = this.currentUser(username);
      this.validatePage(page, size);
      this.validateOptionalPositive(courseId, "courseId");
      this.validateOptionalPositive(quizId, "quizId");
      Pageable pageable = PageRequest.of(page, size);
      Page<QuizSubmission> result = this.submissionRepository.searchForStudent(student.getId(), courseId, quizId, pageable);
      Stream var10000 = result.getContent().stream();
      QuizResultAssembler var10001 = this.resultAssembler;
      Objects.requireNonNull(var10001);
      List<QuizResponses.SubmissionSummary> items = var10000.map(var10001::summarize).toList();
      return PageResponse.<QuizResponses.SubmissionSummary>of(items, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
   }

   @Transactional(
      readOnly = true
   )
   public QuizResponses.SubmissionResult getOwnSubmission(String username, Long submissionId) {
      User student = this.currentUser(username);
      if (submissionId != null && submissionId > 0L) {
         QuizSubmission submission = (QuizSubmission)this.submissionRepository.findByIdAndStudentId(submissionId, student.getId()).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Submission not found"));
         return this.resultAssembler.assemble(submission);
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "submissionId: must be positive");
      }
   }

   @Transactional(
      readOnly = true
   )
   public QuizResponses.SubmissionResult getByRequest(String username, String requestId) {
      User student = this.currentUser(username);
      String normalized = this.validateRequestId(requestId);
      QuizSubmission submission = (QuizSubmission)this.submissionRepository.findByStudentIdAndRequestId(student.getId(), normalized).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Submission not found"));
      return this.resultAssembler.assemble(submission);
   }

   private Map<Long, QuizDigest.NormalizedAnswer> normalizeAnswers(List<QuizRequests.AnswerInput> answers) {
      Map<Long, QuizDigest.NormalizedAnswer> normalized = new HashMap();

      for(int index = 0; index < answers.size(); ++index) {
         QuizRequests.AnswerInput answer = (QuizRequests.AnswerInput)answers.get(index);
         if (answer == null || answer.questionId() == null || answer.questionId() <= 0L) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "answers[" + index + "].questionId: must be positive");
         }

         if (normalized.containsKey(answer.questionId())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "answers: duplicate questionId " + answer.questionId());
         }

         String selected = answer.selectedOptionId() == null ? null : answer.selectedOptionId().trim();
         if (selected != null && selected.isEmpty()) {
            selected = null;
         }

         Boolean booleanAnswer = answer.booleanAnswer();
         if (selected == null == (booleanAnswer == null)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "answers[" + index + "]: provide exactly one of selectedOptionId or booleanAnswer");
         }

         normalized.put(answer.questionId(), new QuizDigest.NormalizedAnswer(answer.questionId(), selected, booleanAnswer));
      }

      return normalized;
   }

   private Map<Long, List<QuestionOption>> loadOptions(List<Question> questions) {
      Map<Long, List<QuestionOption>> result = new HashMap();
      if (questions.isEmpty()) {
         return result;
      } else {
         List<Long> questionIds = questions.stream().map(Question::getId).toList();

         for(QuestionOption option : this.optionRepository.findByQuestionIdInOrderByQuestionIdAscSortOrderAscIdAsc(questionIds)) {
            ((List)result.computeIfAbsent(option.getQuestionId(), (key) -> new ArrayList())).add(option);
         }

         return result;
      }
   }

   private void requireOpen(Quiz quiz, Instant now) {
      if (quiz.getOpenAt() != null && now.isBefore(quiz.getOpenAt())) {
         throw new BusinessException(ErrorCode.QUIZ_STATE_CONFLICT, "Quiz is not open yet");
      } else if (quiz.getCloseAt() != null && !now.isBefore(quiz.getCloseAt())) {
         throw new BusinessException(ErrorCode.QUIZ_STATE_CONFLICT, "Quiz is closed");
      }
   }

   private void requireEnrollment(Long studentId, Long courseId) {
      if (!this.enrollmentRepository.existsByStudentIdAndCourseId(studentId, courseId)) {
         throw new BusinessException(ErrorCode.ENROLLMENT_REQUIRED, "Enrollment required to access quizzes");
      }
   }

   private String validateRequestId(String requestId) {
      if (requestId != null && !requestId.isBlank()) {
         String trimmed = requestId.trim();
         if (trimmed.length() > 128) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "requestId: must be at most 128 characters");
         } else {
            return trimmed;
         }
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "requestId: must not be blank");
      }
   }

   private User currentUser(String username) {
      return (User)this.userRepository.findByUsername(username).orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "User not found"));
   }

   private void validateQuizId(Long quizId) {
      if (quizId == null || quizId <= 0L) {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "quizId: must be positive");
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

   private Instant now() {
      return Instant.now(this.clock).truncatedTo(ChronoUnit.MICROS);
   }

   @Generated
   public StudentQuizService(final Clock clock, final UserRepository userRepository, final CourseRepository courseRepository, final ChapterRepository chapterRepository, final EnrollmentRepository enrollmentRepository, final QuizRepository quizRepository, final QuestionRepository questionRepository, final QuestionOptionRepository optionRepository, final QuizSubmissionRepository submissionRepository, final SubmissionAnswerRepository answerRepository, final SubmissionAnswerOptionRepository answerOptionRepository, final QuizResultAssembler resultAssembler) {
      this.clock = clock;
      this.userRepository = userRepository;
      this.courseRepository = courseRepository;
      this.chapterRepository = chapterRepository;
      this.enrollmentRepository = enrollmentRepository;
      this.quizRepository = quizRepository;
      this.questionRepository = questionRepository;
      this.optionRepository = optionRepository;
      this.submissionRepository = submissionRepository;
      this.answerRepository = answerRepository;
      this.answerOptionRepository = answerOptionRepository;
      this.resultAssembler = resultAssembler;
   }
}
