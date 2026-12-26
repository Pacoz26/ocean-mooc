package com.oceanmooc.backend.auth;

import java.util.Optional;

import com.oceanmooc.backend.common.ErrorCode;
import com.oceanmooc.backend.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Resolves a failed user insert to a known unique-key conflict.
 *
 * <p>Runs in a new transaction because the registration transaction is already
 * marked rollback-only after a constraint violation. Only conflicts that are
 * actually visible as an existing username/email are mapped; anything else is
 * rethrown by the caller and surfaces as a server error.</p>
 */
@Component
@RequiredArgsConstructor
public class RegistrationConflictResolver {

    private final UserRepository userRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public Optional<ErrorCode> detectConflict(String username, String email) {
        if (userRepository.existsByUsername(username)) {
            return Optional.of(ErrorCode.USERNAME_TAKEN);
        }
        if (userRepository.existsByEmail(email)) {
            return Optional.of(ErrorCode.EMAIL_TAKEN);
        }
        return Optional.empty();
    }
}
