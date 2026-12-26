package com.oceanmooc.backend.config;

import com.oceanmooc.backend.security.CustomUserDetailsService;
import com.oceanmooc.backend.security.JwtAuthenticationFilter;
import com.oceanmooc.backend.security.RestAccessDeniedHandler;
import com.oceanmooc.backend.security.RestAuthenticationEntryPoint;
import jakarta.servlet.http.HttpServletRequest;
import lombok.Generated;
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
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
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
public class SecurityConfig {
   private final JwtAuthenticationFilter jwtAuthenticationFilter;
   private final RestAuthenticationEntryPoint restAuthenticationEntryPoint;
   private final RestAccessDeniedHandler restAccessDeniedHandler;
   private final CustomUserDetailsService userDetailsService;
   @Value("${spring.h2.console.enabled:false}")
   private boolean h2ConsoleEnabled;

   @Bean
   SecurityFilterChain securityFilterChain(HttpSecurity http, @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping handlerMapping) throws Exception {
      RequestMatcher unmappedApiRequest = new UnmappedApiRequestMatcher(handlerMapping);
      http.csrf(AbstractHttpConfigurer::disable).cors(Customizer.withDefaults()).headers((headers) -> {
         if (this.h2ConsoleEnabled) {
            headers.frameOptions((frame) -> frame.sameOrigin());
         }

      }).sessionManagement((session) -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)).authorizeHttpRequests((auth) -> {
         ((AuthorizeHttpRequestsConfigurer.AuthorizedUrl)auth.requestMatchers(new String[]{"/api/auth/register", "/api/auth/login", "/api/health", "/actuator/health"})).permitAll();
         if (this.h2ConsoleEnabled) {
            ((AuthorizeHttpRequestsConfigurer.AuthorizedUrl)auth.requestMatchers(new String[]{"/h2-console/**"})).permitAll();
         }

         ((AuthorizeHttpRequestsConfigurer.AuthorizedUrl)auth.requestMatchers(new RequestMatcher[]{unmappedApiRequest})).permitAll();
         ((AuthorizeHttpRequestsConfigurer.AuthorizedUrl)((AuthorizeHttpRequestsConfigurer.AuthorizedUrl)((AuthorizeHttpRequestsConfigurer.AuthorizedUrl)((AuthorizeHttpRequestsConfigurer.AuthorizedUrl)auth.requestMatchers(new String[]{"/api/admin/**", "/api/v1/admin/**"})).hasRole("ADMIN").requestMatchers(new String[]{"/api/teacher/**", "/api/v1/teacher/**"})).hasRole("TEACHER").requestMatchers(new String[]{"/api/student/**", "/api/v1/student/**"})).hasRole("STUDENT").anyRequest()).authenticated();
      }).exceptionHandling((exceptions) -> exceptions.authenticationEntryPoint(this.restAuthenticationEntryPoint).accessDeniedHandler(this.restAccessDeniedHandler)).authenticationProvider(this.authenticationProvider()).addFilterBefore(this.jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
      return (SecurityFilterChain)http.build();
   }

   @Bean
   PasswordEncoder passwordEncoder() {
      return new BCryptPasswordEncoder();
   }

   @Bean
   AuthenticationProvider authenticationProvider() {
      DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
      provider.setUserDetailsService(this.userDetailsService);
      provider.setPasswordEncoder(this.passwordEncoder());
      return provider;
   }

   @Bean
   AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
      return configuration.getAuthenticationManager();
   }

   @Generated
   public SecurityConfig(final JwtAuthenticationFilter jwtAuthenticationFilter, final RestAuthenticationEntryPoint restAuthenticationEntryPoint, final RestAccessDeniedHandler restAccessDeniedHandler, final CustomUserDetailsService userDetailsService) {
      this.jwtAuthenticationFilter = jwtAuthenticationFilter;
      this.restAuthenticationEntryPoint = restAuthenticationEntryPoint;
      this.restAccessDeniedHandler = restAccessDeniedHandler;
      this.userDetailsService = userDetailsService;
   }

   private static final class UnmappedApiRequestMatcher implements RequestMatcher {
      private final RequestMappingHandlerMapping handlerMapping;

      private UnmappedApiRequestMatcher(RequestMappingHandlerMapping handlerMapping) {
         this.handlerMapping = handlerMapping;
      }

      public boolean matches(HttpServletRequest request) {
         String path = request.getRequestURI();
         if (path != null && (path.equals("/api") || path.startsWith("/api/"))) {
            try {
               HandlerExecutionChain handler = this.handlerMapping.getHandler(request);
               return handler == null;
            } catch (HttpRequestMethodNotSupportedException var4) {
               return false;
            } catch (Exception var5) {
               return false;
            }
         } else {
            return false;
         }
      }
   }
}
