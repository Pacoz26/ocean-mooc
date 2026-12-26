package com.oceanmooc.backend.config;

import com.fasterxml.jackson.databind.cfg.CoercionAction;
import com.fasterxml.jackson.databind.cfg.CoercionInputShape;
import com.fasterxml.jackson.databind.type.LogicalType;
import java.util.List;
import lombok.Generated;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@EnableConfigurationProperties({CorsProperties.class})
public class WebConfig implements WebMvcConfigurer {
   private final CorsProperties corsProperties;

   @Bean
   Jackson2ObjectMapperBuilderCustomizer strictJsonCoercionCustomizer() {
      return (builder) -> builder.postConfigurer((objectMapper) -> {
            objectMapper.coercionConfigFor(LogicalType.Textual).setCoercion(CoercionInputShape.Integer, CoercionAction.Fail).setCoercion(CoercionInputShape.Float, CoercionAction.Fail).setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail);
            objectMapper.coercionConfigFor(LogicalType.Integer).setCoercion(CoercionInputShape.String, CoercionAction.Fail);
            objectMapper.coercionConfigFor(LogicalType.Float).setCoercion(CoercionInputShape.String, CoercionAction.Fail);
            objectMapper.coercionConfigFor(LogicalType.Boolean).setCoercion(CoercionInputShape.String, CoercionAction.Fail);
         });
   }

   public void addCorsMappings(CorsRegistry registry) {
      List<String> allowedOrigins = this.corsProperties.getAllowedOrigins();
      if (!allowedOrigins.isEmpty()) {
         registry.addMapping("/api/**").allowedOrigins((String[])allowedOrigins.toArray((x$0) -> new String[x$0])).allowedMethods(new String[]{"GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"}).allowedHeaders(new String[]{"*"}).maxAge(3600L);
      }
   }

   @Generated
   public WebConfig(final CorsProperties corsProperties) {
      this.corsProperties = corsProperties;
   }
}
