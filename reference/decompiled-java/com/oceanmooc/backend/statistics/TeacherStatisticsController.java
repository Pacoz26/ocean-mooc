package com.oceanmooc.backend.statistics;

import com.oceanmooc.backend.audit.AuditAction;
import com.oceanmooc.backend.audit.AuditService;
import com.oceanmooc.backend.common.ApiResponse;
import com.oceanmooc.backend.common.BusinessException;
import com.oceanmooc.backend.course.dto.PageResponse;
import com.oceanmooc.backend.statistics.dto.StatisticsResponses;
import lombok.Generated;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/v1/teacher/courses/{courseId}"})
public class TeacherStatisticsController {
   private final StatisticsService statisticsService;
   private final AuditService auditService;

   @GetMapping({"/statistics"})
   public ApiResponse<StatisticsResponses.TeacherCourseStatistics> statistics(@AuthenticationPrincipal UserDetails user, @PathVariable Long courseId, @RequestParam(required = false) String from, @RequestParam(required = false) String to) {
      return ApiResponse.<StatisticsResponses.TeacherCourseStatistics>ok(this.statisticsService.courseStatistics(user.getUsername(), courseId, from, to));
   }

   @GetMapping({"/statistics/export"})
   public ResponseEntity<byte[]> exportStatisticsCsv(@AuthenticationPrincipal UserDetails user, @PathVariable Long courseId, @RequestParam(required = false) String from, @RequestParam(required = false) String to, @RequestParam(required = false) String keyword) {
      try {
         StudentCsvExporter.CsvExportDocument document = this.statisticsService.exportStudentsCsv(user.getUsername(), courseId, from, to, keyword);
         return ((ResponseEntity.BodyBuilder)((ResponseEntity.BodyBuilder)((ResponseEntity.BodyBuilder)ResponseEntity.ok().contentType(MediaType.parseMediaType("text/csv;charset=UTF-8")).header("Content-Disposition", new String[]{"attachment; filename=\"" + document.filename() + "\""})).header("X-Export-Rows", new String[]{String.valueOf(document.rowCount())})).header("Cache-Control", new String[]{"no-store"})).body(document.content());
      } catch (BusinessException var9) {
         BusinessException exception = var9;

         try {
            this.auditService.recordFailureByUsername(user.getUsername(), AuditAction.EXPORT_CSV, "COURSE", courseId, exception.getMessage());
         } catch (RuntimeException var8) {
         }

         throw var9;
      }
   }

   @GetMapping({"/students"})
   public ApiResponse<PageResponse<StatisticsResponses.TeacherStudentRow>> students(@AuthenticationPrincipal UserDetails user, @PathVariable Long courseId, @RequestParam(required = false) String from, @RequestParam(required = false) String to, @RequestParam(required = false) String keyword, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
      return ApiResponse.<PageResponse<StatisticsResponses.TeacherStudentRow>>ok(this.statisticsService.courseStudents(user.getUsername(), courseId, from, to, keyword, page, size));
   }

   @Generated
   public TeacherStatisticsController(final StatisticsService statisticsService, final AuditService auditService) {
      this.statisticsService = statisticsService;
      this.auditService = auditService;
   }
}
