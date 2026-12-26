package com.oceanmooc.backend.security;

import java.io.IOException;
import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.oceanmooc.backend.common.ApiResponse;
import com.oceanmooc.backend.common.ErrorCode;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    public static final String CORRELATION_ID_HEADER = "X-Correlation-Id";

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;
    private final ObjectMapper objectMapper;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        if (!authenticate(request, response)) {
            return;
        }
        // Only authentication runs inside the fault boundary. Downstream controller or
        // filter exceptions keep their normal Servlet/Spring MVC handling.
        filterChain.doFilter(request, response);
    }

    /**
     * @return {@code true} when the request may continue down the filter chain;
     *         {@code false} when an authentication-stage failure response was written.
     */
    private boolean authenticate(HttpServletRequest request, HttpServletResponse response) {
        String authorization = request.getHeader("Authorization");
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return true;
        }

        String token = authorization.substring(7);
        try {
            String username = jwtService.extractUsername(token);
            if (username != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                UserDetails userDetails = userDetailsService.loadUserByUsername(username);
                if (jwtService.isTokenValid(token, userDetails)) {
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(
                                    userDetails,
                                    null,
                                    userDetails.getAuthorities()
                            );
                    authentication.setDetails(
                            new WebAuthenticationDetailsSource().buildDetails(request)
                    );
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            }
            return true;
        } catch (JwtException | IllegalArgumentException | UsernameNotFoundException exception) {
            // Only token/user-lookup failures are treated as unauthenticated requests.
            // Other failures (for example a database outage) must not be hidden as 401s.
            // Log the exception type only: never the token or credentials.
            SecurityContextHolder.clearContext();
            log.debug(
                    "Bearer token rejected on {} {}: {}",
                    request.getMethod(),
                    request.getRequestURI(),
                    exception.getClass().getSimpleName()
            );
            return true;
        } catch (RuntimeException exception) {
            return writeInternalError(request, response, exception);
        }
    }

    private boolean writeInternalError(
            HttpServletRequest request,
            HttpServletResponse response,
            RuntimeException exception
    ) {
        SecurityContextHolder.clearContext();
        String correlationId = UUID.randomUUID().toString();
        log.error(
                "Authentication failure on {} {} [correlationId={}, type={}]",
                request.getMethod(),
                request.getRequestURI(),
                correlationId,
                exception.getClass().getName()
        );
        if (response.isCommitted()) {
            throw exception;
        }
        try {
            response.resetBuffer();
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            response.setHeader(CORRELATION_ID_HEADER, correlationId);
            objectMapper.writeValue(
                    response.getWriter(),
                    ApiResponse.error(ErrorCode.INTERNAL_ERROR, "Internal server error")
            );
        } catch (IOException writeFailure) {
            log.error(
                    "Failed to write authentication failure response on {} {} "
                            + "[correlationId={}, type={}]",
                    request.getMethod(),
                    request.getRequestURI(),
                    correlationId,
                    writeFailure.getClass().getName()
            );
        }
        return false;
    }
}
