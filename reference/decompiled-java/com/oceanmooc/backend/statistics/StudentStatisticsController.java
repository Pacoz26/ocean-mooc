package com.oceanmooc.backend.statistics;

import com.oceanmooc.backend.common.ApiResponse;
import com.oceanmooc.backend.statistics.dto.StatisticsResponses;
import lombok.Generated;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/v1/student/statistics"})
public class StudentStatisticsController {
   private final StatisticsService statisticsService;

   @GetMapping
   public ApiResponse<StatisticsResponses.StudentOverview> overview(@AuthenticationPrincipal UserDetails user) {
      return ApiResponse.<StatisticsResponses.StudentOverview>ok(this.statisticsService.studentOverview(user.getUsername()));
   }

   @Generated
   public StudentStatisticsController(final StatisticsService statisticsService) {
      this.statisticsService = statisticsService;
   }
}
