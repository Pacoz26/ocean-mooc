package com.oceanmooc.backend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.oceanmooc.backend.common.ApiResponse;
import com.oceanmooc.backend.common.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.Generated;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

@Component
public class RestAccessDeniedHandler implements AccessDeniedHandler {
   private final ObjectMapper objectMapper;

   public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException accessDeniedException) throws IOException {
      response.setStatus(403);
      response.setContentType("application/json");
      response.setCharacterEncoding("UTF-8");
      this.objectMapper.writeValue(response.getWriter(), ApiResponse.error(ErrorCode.FORBIDDEN, "Access denied"));
   }

   @Generated
   public RestAccessDeniedHandler(final ObjectMapper objectMapper) {
      this.objectMapper = objectMapper;
   }
}
