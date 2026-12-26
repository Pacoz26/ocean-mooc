package com.oceanmooc.backend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.oceanmooc.backend.common.ApiResponse;
import com.oceanmooc.backend.common.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.Generated;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {
   private final ObjectMapper objectMapper;

   public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException authException) throws IOException {
      response.setStatus(401);
      response.setContentType("application/json");
      response.setCharacterEncoding("UTF-8");
      this.objectMapper.writeValue(response.getWriter(), ApiResponse.error(ErrorCode.UNAUTHORIZED, "Authentication required"));
   }

   @Generated
   public RestAuthenticationEntryPoint(final ObjectMapper objectMapper) {
      this.objectMapper = objectMapper;
   }
}
