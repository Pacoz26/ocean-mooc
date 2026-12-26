package com.oceanmooc.backend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.oceanmooc.backend.common.ApiResponse;
import com.oceanmooc.backend.common.ErrorCode;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
   public static final String CORRELATION_ID_HEADER = "X-Correlation-Id";
   private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);
   private final JwtService jwtService;
   private final CustomUserDetailsService userDetailsService;
   private final ObjectMapper objectMapper;

   protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
      if (this.authenticate(request, response)) {
         filterChain.doFilter(request, response);
      }
   }

   private boolean authenticate(HttpServletRequest request, HttpServletResponse response) {
      String authorization = request.getHeader("Authorization");
      if (authorization != null && authorization.startsWith("Bearer ")) {
         String token = authorization.substring(7);

         try {
            String username = this.jwtService.extractUsername(token);
            if (username != null && SecurityContextHolder.getContext().getAuthentication() == null) {
               UserDetails userDetails = this.userDetailsService.loadUserByUsername(username);
               if (this.jwtService.isTokenValid(token, userDetails)) {
                  UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(userDetails, (Object)null, userDetails.getAuthorities());
                  authentication.setDetails((new WebAuthenticationDetailsSource()).buildDetails(request));
                  SecurityContextHolder.getContext().setAuthentication(authentication);
               }
            }

            return true;
         } catch (IllegalArgumentException | UsernameNotFoundException | JwtException exception) {
            SecurityContextHolder.clearContext();
            log.debug("Bearer token rejected on {} {}: {}", new Object[]{request.getMethod(), request.getRequestURI(), exception.getClass().getSimpleName()});
            return true;
         } catch (RuntimeException exception) {
            return this.writeInternalError(request, response, exception);
         }
      } else {
         return true;
      }
   }

   private boolean writeInternalError(HttpServletRequest request, HttpServletResponse response, RuntimeException exception) {
      SecurityContextHolder.clearContext();
      String correlationId = UUID.randomUUID().toString();
      log.error("Authentication failure on {} {} [correlationId={}, type={}]", new Object[]{request.getMethod(), request.getRequestURI(), correlationId, exception.getClass().getName()});
      if (response.isCommitted()) {
         throw exception;
      } else {
         try {
            response.resetBuffer();
            response.setStatus(500);
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            response.setHeader("X-Correlation-Id", correlationId);
            this.objectMapper.writeValue(response.getWriter(), ApiResponse.error(ErrorCode.INTERNAL_ERROR, "Internal server error"));
         } catch (IOException writeFailure) {
            log.error("Failed to write authentication failure response on {} {} [correlationId={}, type={}]", new Object[]{request.getMethod(), request.getRequestURI(), correlationId, writeFailure.getClass().getName()});
         }

         return false;
      }
   }

   @Generated
   public JwtAuthenticationFilter(final JwtService jwtService, final CustomUserDetailsService userDetailsService, final ObjectMapper objectMapper) {
      this.jwtService = jwtService;
      this.userDetailsService = userDetailsService;
      this.objectMapper = objectMapper;
   }
}
