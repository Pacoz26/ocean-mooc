package com.oceanmooc.backend.statistics;

import com.oceanmooc.backend.common.BusinessException;
import com.oceanmooc.backend.common.ErrorCode;
import com.oceanmooc.backend.statistics.dto.StatisticsResponses;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class StudentCsvExporter {
   public static final int MAX_ROWS = 5000;
   private static final DateTimeFormatter FILE_TIME;
   private static final String HEADER;

   private StudentCsvExporter() {
   }

   public static CsvExportDocument export(Long courseId, List<StatisticsResponses.TeacherStudentRow> rows, Instant generatedAt) {
      validateRowCount((long)rows.size());
      List<String> lines = new ArrayList(rows.size() + 1);
      lines.add(HEADER);

      for(StatisticsResponses.TeacherStudentRow row : rows) {
         List<String> cells = new ArrayList(12);
         cells.add(String.valueOf(courseId));
         cells.add(String.valueOf(row.studentId()));
         cells.add(row.username());
         cells.add(row.displayName());
         cells.add(row.joinedAt() == null ? "" : row.joinedAt().toString());
         cells.add(formatNumber(row.progressPercent()));
         cells.add(row.completed() ? "是" : "否");
         cells.add(formatNumber(row.coveredSeconds()));
         cells.add(String.valueOf(row.totalDurationSeconds()));
         cells.add(formatNumber(row.activeSeconds()));
         cells.add(String.valueOf(row.noteCount()));
         cells.add(quizSummary(row.quizzes()));
         List<String> escaped = new ArrayList(cells.size());

         for(String cell : cells) {
            escaped.add(escapeCell(cell));
         }

         lines.add(String.join(",", escaped));
      }

      String csv = "\ufeff" + String.join("\r\n", lines) + "\r\n";
      String filename = String.format(Locale.ROOT, "course-%d-students-%s.csv", courseId, FILE_TIME.format(generatedAt));
      return new CsvExportDocument(filename, csv.getBytes(StandardCharsets.UTF_8), rows.size());
   }

   public static void validateRowCount(long rowCount) {
      if (rowCount > 5000L) {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "export exceeds 5000 student rows");
      }
   }

   static String escapeCell(String raw) {
      String value = raw == null ? "" : raw;
      if (needsFormulaGuard(value)) {
         value = "'" + value;
      }

      boolean quote = value.indexOf(44) >= 0 || value.indexOf(34) >= 0 || value.indexOf(10) >= 0 || value.indexOf(13) >= 0 || !value.isEmpty() && (Character.isWhitespace(value.charAt(0)) || Character.isWhitespace(value.charAt(value.length() - 1)));
      if (quote) {
         value = "\"" + value.replace("\"", "\"\"") + "\"";
      }

      return value;
   }

   static boolean needsFormulaGuard(String value) {
      String trimmed = value.stripLeading();
      if (trimmed.isEmpty()) {
         return false;
      } else {
         char first = trimmed.charAt(0);
         return first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r';
      }
   }

   private static String quizSummary(List<StatisticsResponses.StudentQuizBest> quizzes) {
      if (quizzes != null && !quizzes.isEmpty()) {
         List<String> parts = new ArrayList(quizzes.size());

         for(StatisticsResponses.StudentQuizBest quiz : quizzes) {
            String chapter = quiz.chapterTitle() != null && !quiz.chapterTitle().isBlank() ? quiz.chapterTitle() : "未分章";
            StringBuilder part = new StringBuilder();
            part.append(chapter).append("·测验#").append(quiz.quizId()).append(":");
            if (quiz.bestScore() == null) {
               part.append("暂无成绩");
            } else {
               part.append(formatNumber(quiz.bestScore().doubleValue())).append("/").append(formatNumber(quiz.maxScore().doubleValue()));
               if (quiz.bestPercent() != null) {
                  part.append("(").append(formatNumber(quiz.bestPercent())).append("%)");
               }

               part.append("·").append(quiz.submissionCount()).append("次");
            }

            parts.add(part.toString());
         }

         return String.join("；", parts);
      } else {
         return "无测验";
      }
   }

   private static String formatNumber(double value) {
      return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toPlainString();
   }

   static {
      FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);
      HEADER = String.join(",", "课程ID", "学生ID", "用户名", "显示名", "加入时间(UTC)", "课程完成度(%)", "是否达标", "覆盖时长(秒)", "课程总时长(秒)", "有效学习时长(秒)", "笔记数量", "测验最高分摘要");
   }

   public static record CsvExportDocument(String filename, byte[] content, int rowCount) {
   }
}
