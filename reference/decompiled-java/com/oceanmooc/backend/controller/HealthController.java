package com.oceanmooc.backend.controller;

import com.oceanmooc.backend.common.ApiResponse;
import java.time.Instant;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api"})
public class HealthController {
   @GetMapping({"/health"})
   public ApiResponse<Map<String, Object>> health() {
      return ApiResponse.<Map<String, Object>>ok(Map.of("status", "UP", "service", "ocean-mooc-backend", "timestamp", Instant.now().toString()));
   }
}
