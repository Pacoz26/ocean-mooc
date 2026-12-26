package com.oceanmooc.backend.config;

import com.oceanmooc.backend.user.Role;
import com.oceanmooc.backend.user.RoleEntity;
import com.oceanmooc.backend.user.RoleRepository;
import com.oceanmooc.backend.user.User;
import com.oceanmooc.backend.user.UserRepository;
import com.oceanmooc.backend.user.UserRole;
import com.oceanmooc.backend.user.UserRoleRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Seeds fixed demo accounts. Only active in the explicit demo/test/portable profiles
 * AND when {@code app.demo.seed-enabled=true}; the mysql/production configuration never
 * creates default accounts, even if the flag leaks into the environment.
 */
@Component
@Order(1)
@Profile("(demo | test | portable) & !mysql")
@ConditionalOnProperty(name = "app.demo.seed-enabled", havingValue = "true")
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;

    @Override
    public void run(String... args) {
        log.warn("Demo seed accounts are enabled for this environment");
        createIfMissing("student", "student@oceanmooc.local", "Student@12345", Role.STUDENT);
        createIfMissing("teacher", "teacher@oceanmooc.local", "Teacher@12345", Role.TEACHER);
        createIfMissing("admin", "admin@oceanmooc.local", "Admin@12345", Role.ADMIN);
    }

    private void createIfMissing(
            String username,
            String email,
            String rawPassword,
            Role role
    ) {
        User user = userRepository.findByUsername(username)
                .or(() -> userRepository.findByEmail(email))
                .orElseGet(() -> userRepository.save(User.builder()
                        .username(username)
                        .email(email)
                        .displayName(username)
                        .passwordHash(passwordEncoder.encode(rawPassword))
                        .role(role)
                        .enabled(true)
                        .build()));
        if (user.getDisplayName() == null || user.getDisplayName().isBlank()) {
            user.setDisplayName(user.getUsername());
            userRepository.save(user);
        }
        RoleEntity roleEntity = roleRepository.findByName(role)
                .orElseThrow(() -> new IllegalStateException("Role is not seeded: " + role));
        if (!userRoleRepository.existsByUserIdAndRoleId(user.getId(), roleEntity.getId())) {
            userRoleRepository.save(UserRole.builder()
                    .userId(user.getId())
                    .roleId(roleEntity.getId())
                    .grantedBy(null)
                    .build());
        }
    }
}
