package com.oceanmooc.backend.auth;

import com.oceanmooc.backend.auth.dto.AuthResponse;
import com.oceanmooc.backend.auth.dto.LoginRequest;
import com.oceanmooc.backend.auth.dto.RegisterRequest;
import java.util.List;

import com.oceanmooc.backend.auth.dto.UserProfile;
import com.oceanmooc.backend.common.BusinessException;
import com.oceanmooc.backend.common.ErrorCode;
import com.oceanmooc.backend.security.CustomUserDetailsService;
import com.oceanmooc.backend.security.JwtService;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;
    private final RegistrationConflictResolver registrationConflictResolver;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.username())) {
            throw new BusinessException(ErrorCode.USERNAME_TAKEN, "Username is already taken");
        }
        if (userRepository.existsByEmail(request.email())) {
            throw new BusinessException(ErrorCode.EMAIL_TAKEN, "Email is already registered");
        }

        User user = User.builder()
                .username(request.username())
                .email(request.email())
                .displayName(request.username())
                .passwordHash(passwordEncoder.encode(request.password()))
                .role(Role.STUDENT)
                .enabled(true)
                .build();

        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            // The pre-checks above cannot stop a concurrent registration. Map only
            // conflicts that are visible as an existing username/email; any other
            // integrity failure keeps its original (500) outcome.
            ErrorCode conflict = registrationConflictResolver
                    .detectConflict(request.username(), request.email())
                    .orElseThrow(() -> exception);
            log.debug("Resolved concurrent registration conflict as {}", conflict);
            String message = conflict == ErrorCode.USERNAME_TAKEN
                    ? "Username is already taken"
                    : "Email is already registered";
            throw new BusinessException(conflict, message);
        }

        // Direct registration always grants STUDENT only; client-supplied roles are ignored.
        grantRole(user.getId(), Role.STUDENT);

        return buildAuthResponse(user);
    }

    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByUsername(request.username())
                .orElseThrow(() -> new BusinessException(
                        ErrorCode.BAD_CREDENTIALS,
                        "Invalid username or password"
                ));
        if (!user.isEnabled()) {
            throw new BusinessException(ErrorCode.BAD_CREDENTIALS, "Invalid username or password");
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.BAD_CREDENTIALS, "Invalid username or password");
        }
        return buildAuthResponse(user);
    }

    public UserProfile me(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException(
                        ErrorCode.UNAUTHORIZED,
                        "User not found"
                ));
        return toProfile(user);
    }

    private AuthResponse buildAuthResponse(User user) {
        UserDetails userDetails = userDetailsService.loadUserByUsername(user.getUsername());
        String token = jwtService.generateToken(
                userDetails,
                user.getId(),
                user.getRole().name()
        );
        return new AuthResponse(token, toProfile(user));
    }

    private UserProfile toProfile(User user) {
        return new UserProfile(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getRole(),
                user.getDisplayName(),
                loadRoles(user.getId())
        );
    }

    private List<Role> loadRoles(Long userId) {
        return userRoleRepository.findRoleNamesByUserId(userId)
                .stream()
                .sorted()
                .toList();
    }

    private void grantRole(Long userId, Role role) {
        RoleEntity roleEntity = roleRepository.findByName(role)
                .orElseThrow(() -> new IllegalStateException("Role is not seeded: " + role));
        if (!userRoleRepository.existsByUserIdAndRoleId(userId, roleEntity.getId())) {
            userRoleRepository.save(UserRole.builder()
                    .userId(userId)
                    .roleId(roleEntity.getId())
                    .grantedBy(null)
                    .build());
        }
    }
}
