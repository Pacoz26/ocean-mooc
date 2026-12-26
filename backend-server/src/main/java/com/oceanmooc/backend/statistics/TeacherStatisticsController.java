package com.oceanmooc.backend.statistics;

import com.oceanmooc.backend.audit.AuditAction;
import com.oceanmooc.backend.audit.AuditService;
import com.oceanmooc.backend.common.ApiResponse;
import com.oceanmooc.backend.common.BusinessException;
import com.oceanmooc.backend.course.dto.PageResponse;
import com.oceanmooc.backend.statistics.dto.StatisticsResponses;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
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
@RequestMapping("/api/v1/teacher/courses/{courseId}")
@RequiredArgsConstructor
public class TeacherStatisticsController {

    private final StatisticsService statisticsService;
    private final AuditService auditService;

    @GetMapping("/statistics")
    public ApiResponse<StatisticsResponses.TeacherCourseStatistics> statistics(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long courseId,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to
    ) {
        return ApiResponse.ok(statisticsService.courseStatistics(
                user.getUsername(), courseId, from, to
        ));
    }

    @GetMapping("/statistics/export")
    public ResponseEntity<byte[]> exportStatisticsCsv(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long courseId,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) String keyword
    ) {
        try {
            StudentCsvExporter.CsvExportDocument document =
                    statisticsService.exportStudentsCsv(
                            user.getUsername(),
                            courseId,
                            from,
                            to,
                            keyword
                    );
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                    .header(
                            HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"" + document.filename() + "\""
                    )
                    .header("X-Export-Rows", String.valueOf(document.rowCount()))
                    .header(HttpHeaders.CACHE_CONTROL, "no-store")
                    .body(document.content());
        } catch (BusinessException exception) {
            try {
                auditService.recordFailureByUsername(
                        user.getUsername(),
                        AuditAction.EXPORT_CSV,
                        AuditService.TARGET_COURSE,
                        courseId,
                        exception.getMessage()
                );
            } catch (RuntimeException ignored) {
                // Never mask the original export error if the failure trace cannot be stored.
            }
            throw exception;
        }
    }

    @GetMapping("/students")
    public ApiResponse<PageResponse<StatisticsResponses.TeacherStudentRow>> students(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long courseId,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(statisticsService.courseStudents(
                user.getUsername(),
                courseId,
                from,
                to,
                keyword,
                page,
                size
        ));
    }
}
