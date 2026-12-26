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

/**
 * Rejects mixed deployment and demo/test profiles before any bean (including the
 * datasource, Flyway and demo seed initializer) is created.
 *
 * <p>Runs after {@code ConfigDataEnvironmentPostProcessor} so active profiles from
 * configuration files, command-line arguments, profile groups and includes are
 * visible. The failure message lists only profile names, never datasource URLs or
 * credentials.</p>
 */
public class ProfileIsolationEnvironmentPostProcessor
        implements EnvironmentPostProcessor, Ordered {

    private static final String MYSQL_PROFILE = "mysql";
    private static final String DEMO_PROFILE = "demo";
    private static final String TEST_PROFILE = "test";
    private static final String PORTABLE_PROFILE = "portable";

    @Override
    public void postProcessEnvironment(
            ConfigurableEnvironment environment,
            SpringApplication application
    ) {
        Set<String> effectiveProfiles = resolveEffectiveProfiles(environment);
        boolean hasMysql = effectiveProfiles.contains(MYSQL_PROFILE);
        boolean hasDemo = effectiveProfiles.contains(DEMO_PROFILE);
        boolean hasTest = effectiveProfiles.contains(TEST_PROFILE);
        boolean hasPortable = effectiveProfiles.contains(PORTABLE_PROFILE);
        boolean hasLocalH2 = hasDemo || hasTest || hasPortable;
        boolean localProfilesMixed = hasPortable && (hasDemo || hasTest);
        if ((hasMysql && hasLocalH2) || localProfilesMixed) {
            List<String> conflicting = new ArrayList<>();
            if (hasDemo) {
                conflicting.add(DEMO_PROFILE);
            }
            if (hasMysql) {
                conflicting.add(MYSQL_PROFILE);
            }
            if (hasPortable) {
                conflicting.add(PORTABLE_PROFILE);
            }
            if (hasTest) {
                conflicting.add(TEST_PROFILE);
            }
            Collections.sort(conflicting);
            throw new IllegalStateException(
                    "Conflicting active profiles: " + String.join(", ", conflicting)
            );
        }
    }

    private Set<String> resolveEffectiveProfiles(ConfigurableEnvironment environment) {
        Set<String> profiles = new LinkedHashSet<>();
        Deque<String> pending = new ArrayDeque<>();
        addProfiles(profiles, pending, environment.getActiveProfiles());
        addProfiles(profiles, pending, environment.getProperty("spring.profiles.active"));
        addProfiles(profiles, pending, environment.getProperty("spring.profiles.include"));

        while (!pending.isEmpty()) {
            String profile = pending.poll();
            addProfiles(
                    profiles,
                    pending,
                    environment.getProperty("spring.profiles.group." + profile)
            );
        }
        return profiles;
    }

    private static void addProfiles(
            Set<String> profiles,
            Deque<String> pending,
            String... rawProfiles
    ) {
        if (rawProfiles == null) {
            return;
        }
        for (String rawProfile : rawProfiles) {
            if (rawProfile == null) {
                continue;
            }
            for (String token : rawProfile.split(",")) {
                String profile = token.trim();
                if (!profile.isEmpty() && profiles.add(profile)) {
                    pending.add(profile);
                }
            }
        }
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
