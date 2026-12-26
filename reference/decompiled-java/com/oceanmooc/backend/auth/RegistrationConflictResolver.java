package com.oceanmooc.backend.auth;

import com.oceanmooc.backend.common.ErrorCode;
import com.oceanmooc.backend.user.UserRepository;
import java.util.Optional;
import lombok.Generated;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class RegistrationConflictResolver {
   private final UserRepository userRepository;

   @Transactional(
      propagation = Propagation.REQUIRES_NEW,
      readOnly = true
   )
   public Optional<ErrorCode> detectConflict(String username, String email) {
      if (this.userRepository.existsByUsername(username)) {
         return Optional.of(ErrorCode.USERNAME_TAKEN);
      } else {
         return this.userRepository.existsByEmail(email) ? Optional.of(ErrorCode.EMAIL_TAKEN) : Optional.empty();
      }
   }

   @Generated
   public RegistrationConflictResolver(final UserRepository userRepository) {
      this.userRepository = userRepository;
   }
}
