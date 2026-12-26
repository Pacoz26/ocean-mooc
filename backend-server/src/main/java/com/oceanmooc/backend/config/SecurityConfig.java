package com.oceanmooc.backend.config;

import com.oceanmooc.backend.security.CustomUserDetailsService;
import com.oceanmooc.backend.security.JwtAuthenticationFilter;
import com.oceanmooc.backend.security.RestAccessDeniedHandler;
import com.oceanmooc.backend.security.RestAuthenticationEntryPoint;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.servlet.HandlerExecutionChain;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final RestAuthenticationEntryPoint restAuthenticationEntryPoint;
    private final RestAccessDeniedHandler restAccessDeniedHandler;
    private final CustomUserDetailsService userDetailsService;

    @Value("${spring.h2.console.enabled:false}")
    private boolean h2ConsoleEnabled;

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            @Qualifier("requestMappingHandlerMapping")
            RequestMappingHandlerMapping handlerMapping
    ) throws Exception {
        RequestMatcher unmappedApiRequest = new UnmappedApiRequestMatcher(handlerMapping);
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .headers(headers -> {
                    if (h2ConsoleEnabled) {
                        // The H2 console renders in frames; only the demo profile enables it.
                        headers.frameOptions(frame -> frame.sameOrigin());
                    }
                })
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers(
                            "/api/auth/register",
                            "/api/auth/login",
                            "/api/health",
                            "/actuator/health"
                    ).permitAll();
                    if (h2ConsoleEnabled) {
                        auth.requestMatchers("/h2-console/**").permitAll();
                    }
                    // Let unmapped /api paths reach MVC so they return a unified 404
                    // instead of being masked as 401. Paths with a controller mapping
                    // stay subject to the role/authentication rules below.
                    auth.requestMatchers(unmappedApiRequest).permitAll();
                    auth.requestMatchers("/api/admin/**", "/api/v1/admin/**").hasRole("ADMIN")
                            .requestMatchers("/api/teacher/**", "/api/v1/teacher/**").hasRole("TEACHER")
                            .requestMatchers("/api/student/**", "/api/v1/student/**").hasRole("STUDENT")
                            .anyRequest().authenticated();
                })
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(restAuthenticationEntryPoint)
                        .accessDeniedHandler(restAccessDeniedHandler))
                .authenticationProvider(authenticationProvider())
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    @Bean
    AuthenticationManager authenticationManager(AuthenticationConfiguration configuration)
            throws Exception {
        return configuration.getAuthenticationManager();
    }

    private static final class UnmappedApiRequestMatcher implements RequestMatcher {

        private final RequestMappingHandlerMapping handlerMapping;

        private UnmappedApiRequestMatcher(RequestMappingHandlerMapping handlerMapping) {
            this.handlerMapping = handlerMapping;
        }

        @Override
        public boolean matches(HttpServletRequest request) {
            String path = request.getRequestURI();
            if (path == null || !(path.equals("/api") || path.startsWith("/api/"))) {
                return false;
            }
            try {
                HandlerExecutionChain handler = handlerMapping.getHandler(request);
                return handler == null;
            } catch (HttpRequestMethodNotSupportedException exception) {
                // Known path with an unsupported method: let MVC answer 405 with Allow.
                return false;
            } catch (Exception exception) {
                // Fail closed for anything unexpected.
                return false;
            }
        }
    }
}
