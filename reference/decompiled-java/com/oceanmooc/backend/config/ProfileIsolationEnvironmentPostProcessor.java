package com.oceanmooc.backend.config;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;

public class ProfileIsolationEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {
   private static final String MYSQL_PROFILE = "mysql";
   private static final String DEMO_PROFILE = "demo";
   private static final String TEST_PROFILE = "test";
   private static final String PORTABLE_PROFILE = "portable";

   public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
      Set<String> effectiveProfiles = this.resolveEffectiveProfiles(environment);
      boolean hasMysql = effectiveProfiles.contains("mysql");
      boolean hasDemo = effectiveProfiles.contains("demo");
      boolean hasTest = effectiveProfiles.contains("test");
      boolean hasPortable = effectiveProfiles.contains("portable");
      boolean hasLocalH2 = hasDemo || hasTest || hasPortable;
      boolean localProfilesMixed = hasPortable && (hasDemo || hasTest);
      if (hasMysql && hasLocalH2 || localProfilesMixed) {
         List<String> conflicting = new ArrayList();
         if (hasDemo) {
            conflicting.add("demo");
         }

         if (hasMysql) {
            conflicting.add("mysql");
         }

         if (hasPortable) {
            conflicting.add("portable");
         }

         if (hasTest) {
            conflicting.add("test");
         }

         Collections.sort(conflicting);
         throw new IllegalStateException("Conflicting active profiles: " + String.join(", ", conflicting));
      }
   }

   private Set<String> resolveEffectiveProfiles(ConfigurableEnvironment environment) {
      Set<String> profiles = new LinkedHashSet();
      Deque<String> pending = new ArrayDeque();
      addProfiles(profiles, pending, environment.getActiveProfiles());
      addProfiles(profiles, pending, environment.getProperty("spring.profiles.active"));
      addProfiles(profiles, pending, environment.getProperty("spring.profiles.include"));

      while(!pending.isEmpty()) {
         String profile = (String)pending.poll();
         addProfiles(profiles, pending, environment.getProperty("spring.profiles.group." + profile));
      }

      return profiles;
   }

   private static void addProfiles(Set<String> profiles, Deque<String> pending, String... rawProfiles) {
      if (rawProfiles != null) {
         for(String rawProfile : rawProfiles) {
            if (rawProfile != null) {
               for(String token : rawProfile.split(",")) {
                  String profile = token.trim();
                  if (!profile.isEmpty() && profiles.add(profile)) {
                     pending.add(profile);
                  }
               }
            }
         }

      }
   }

   public int getOrder() {
      return Integer.MAX_VALUE;
   }
}
