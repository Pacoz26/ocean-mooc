package com.oceanmooc.backend.quiz;

import com.oceanmooc.backend.course.Chapter;
import com.oceanmooc.backend.course.ChapterRepository;
import com.oceanmooc.backend.quiz.dto.QuizResponses;
import com.oceanmooc.backend.user.User;
import com.oceanmooc.backend.user.UserRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.springframework.stereotype.Component;

@Component
public class QuizResultAssembler {
   private final QuizRepository quizRepository;
   private final ChapterRepository chapterRepository;
   private final UserRepository userRepository;
   private final QuizSubmissionRepository submissionRepository;
   private final SubmissionAnswerRepository answerRepository;
   private final SubmissionAnswerOptionRepository optionRepository;

   public QuizResponses.SubmissionResult assemble(QuizSubmission submission) {
      Quiz quiz = (Quiz)this.quizRepository.findById(submission.getQuizId()).orElse((Object)null);
      Chapter chapter = quiz == null ? null : (Chapter)this.chapterRepository.findById(quiz.getChapterId()).orElse((Object)null);
      User student = (User)this.userRepository.findById(submission.getStudentId()).orElse((Object)null);
      List<SubmissionAnswer> answers = this.answerRepository.findBySubmissionIdOrderBySortOrderAscIdAsc(submission.getId());
      List<Long> answerIds = answers.stream().map(SubmissionAnswer::getId).toList();
      Map<Long, List<SubmissionAnswerOption>> optionsByAnswer = new HashMap();
      if (!answerIds.isEmpty()) {
         for(SubmissionAnswerOption option : this.optionRepository.findBySubmissionAnswerIdInOrderBySubmissionAnswerIdAscSortOrderAscIdAsc(answerIds)) {
            ((List)optionsByAnswer.computeIfAbsent(option.getSubmissionAnswerId(), (key) -> new ArrayList())).add(option);
         }
      }

      List<QuizResponses.AnswerResult> answerResults = new ArrayList();

      for(SubmissionAnswer answer : answers) {
         List<QuizResponses.OptionSnapshot> snapshots = new ArrayList();

         for(SubmissionAnswerOption option : (List)optionsByAnswer.getOrDefault(answer.getId(), List.of())) {
            snapshots.add(new QuizResponses.OptionSnapshot(option.getOptionId(), option.getText(), option.isCorrect()));
         }

         answerResults.add(new QuizResponses.AnswerResult(answer.getQuestionId(), answer.getQuestionType(), answer.getStem(), answer.getExplanation(), answer.getMaxScore(), answer.getEarnedScore(), answer.isCorrect(), answer.getSelectedOptionId(), answer.getBooleanAnswer(), answer.getCorrectOptionId(), answer.getCorrectBoolean(), snapshots));
      }

      return new QuizResponses.SubmissionResult(submission.getId(), submission.getQuizId(), submission.getCourseId(), quiz == null ? null : quiz.getChapterId(), chapter == null ? null : chapter.getTitle(), submission.getStudentId(), student == null ? null : student.getUsername(), student == null ? null : student.getDisplayName(), submission.getRequestId(), this.attemptNumber(submission), submission.getSubmittedAt(), submission.getScore(), submission.getMaxScore(), answerResults);
   }

   public QuizResponses.SubmissionSummary summarize(QuizSubmission submission) {
      Quiz quiz = (Quiz)this.quizRepository.findById(submission.getQuizId()).orElse((Object)null);
      Chapter chapter = quiz == null ? null : (Chapter)this.chapterRepository.findById(quiz.getChapterId()).orElse((Object)null);
      User student = (User)this.userRepository.findById(submission.getStudentId()).orElse((Object)null);
      return new QuizResponses.SubmissionSummary(submission.getId(), submission.getQuizId(), submission.getCourseId(), quiz == null ? null : quiz.getChapterId(), chapter == null ? null : chapter.getTitle(), submission.getStudentId(), student == null ? null : student.getUsername(), student == null ? null : student.getDisplayName(), submission.getRequestId(), this.attemptNumber(submission), submission.getSubmittedAt(), submission.getScore(), submission.getMaxScore());
   }

   private int attemptNumber(QuizSubmission submission) {
      long count = this.submissionRepository.countByStudentIdAndQuizIdAndIdLessThanEqual(submission.getStudentId(), submission.getQuizId(), submission.getId());
      return count > 2147483647L ? Integer.MAX_VALUE : (int)count;
   }

   @Generated
   public QuizResultAssembler(final QuizRepository quizRepository, final ChapterRepository chapterRepository, final UserRepository userRepository, final QuizSubmissionRepository submissionRepository, final SubmissionAnswerRepository answerRepository, final SubmissionAnswerOptionRepository optionRepository) {
      this.quizRepository = quizRepository;
      this.chapterRepository = chapterRepository;
      this.userRepository = userRepository;
      this.submissionRepository = submissionRepository;
      this.answerRepository = answerRepository;
      this.optionRepository = optionRepository;
   }
}
