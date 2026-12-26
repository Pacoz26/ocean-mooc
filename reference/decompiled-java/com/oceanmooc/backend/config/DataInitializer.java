package com.oceanmooc.backend.config;

import com.oceanmooc.backend.user.Role;
import com.oceanmooc.backend.user.RoleEntity;
import com.oceanmooc.backend.user.RoleRepository;
import com.oceanmooc.backend.user.User;
import com.oceanmooc.backend.user.UserRepository;
import com.oceanmooc.backend.user.UserRole;
import com.oceanmooc.backend.user.UserRoleRepository;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Order(1)
@Profile({"(demo | test | portable) & !mysql"})
@ConditionalOnProperty(
   name = {"app.demo.seed-enabled"},
   havingValue = "true"
)
public class DataInitializer implements CommandLineRunner {
   private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);
   private final UserRepository userRepository;
   private final PasswordEncoder passwordEncoder;
   private final RoleRepository roleRepository;
   private final UserRoleRepository userRoleRepository;

   public void run(String... args) {
      log.warn("Demo seed accounts are enabled for this environment");
      this.createIfMissing("student", "student@oceanmooc.local", "Student@12345", Role.STUDENT);
      this.createIfMissing("teacher", "teacher@oceanmooc.local", "Teacher@12345", Role.TEACHER);
      this.createIfMissing("admin", "admin@oceanmooc.local", "Admin@12345", Role.ADMIN);
   }

   private void createIfMissing(String username, String email, String rawPassword, Role role) {
      User user = (User)this.userRepository.findByUsername(username).or(() -> this.userRepository.findByEmail(email)).orElseGet(() -> (User)this.userRepository.save(User.builder().username(username).email(email).displayName(username).passwordHash(this.passwordEncoder.encode(rawPassword)).role(role).enabled(true).build()));
      if (user.getDisplayName() == null || user.getDisplayName().isBlank()) {
         user.setDisplayName(user.getUsername());
         this.userRepository.save(user);
      }

      RoleEntity roleEntity = (RoleEntity)this.roleRepository.findByName(role).orElseThrow(() -> new IllegalStateException("Role is not seeded: " + String.valueOf(role)));
      if (!this.userRoleRepository.existsByUserIdAndRoleId(user.getId(), roleEntity.getId())) {
         this.userRoleRepository.save(UserRole.builder().userId(user.getId()).roleId(roleEntity.getId()).grantedBy((Long)null).build());
      }

   }

   @Generated
   public DataInitializer(final UserRepository userRepository, final PasswordEncoder passwordEncoder, final RoleRepository roleRepository, final UserRoleRepository userRoleRepository) {
      this.userRepository = userRepository;
      this.passwordEncoder = passwordEncoder;
      this.roleRepository = roleRepository;
      this.userRoleRepository = userRoleRepository;
   }
}
