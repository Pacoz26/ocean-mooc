package com.oceanmooc.backend.auth;

import com.oceanmooc.backend.auth.dto.AuthResponse;
import com.oceanmooc.backend.auth.dto.LoginRequest;
import com.oceanmooc.backend.auth.dto.RegisterRequest;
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
import java.util.List;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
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
      if (this.userRepository.existsByUsername(request.username())) {
         throw new BusinessException(ErrorCode.USERNAME_TAKEN, "Username is already taken");
      } else if (this.userRepository.existsByEmail(request.email())) {
         throw new BusinessException(ErrorCode.EMAIL_TAKEN, "Email is already registered");
      } else {
         User user = User.builder().username(request.username()).email(request.email()).displayName(request.username()).passwordHash(this.passwordEncoder.encode(request.password())).role(Role.STUDENT).enabled(true).build();

         try {
            this.userRepository.saveAndFlush(user);
         } catch (DataIntegrityViolationException exception) {
            ErrorCode conflict = (ErrorCode)this.registrationConflictResolver.detectConflict(request.username(), request.email()).orElseThrow(() -> exception);
            log.debug("Resolved concurrent registration conflict as {}", conflict);
            String message = conflict == ErrorCode.USERNAME_TAKEN ? "Username is already taken" : "Email is already registered";
            throw new BusinessException(conflict, message);
         }

         this.grantRole(user.getId(), Role.STUDENT);
         return this.buildAuthResponse(user);
      }
   }

   public AuthResponse login(LoginRequest request) {
      User user = (User)this.userRepository.findByUsername(request.username()).orElseThrow(() -> new BusinessException(ErrorCode.BAD_CREDENTIALS, "Invalid username or password"));
      if (!user.isEnabled()) {
         throw new BusinessException(ErrorCode.BAD_CREDENTIALS, "Invalid username or password");
      } else if (!this.passwordEncoder.matches(request.password(), user.getPasswordHash())) {
         throw new BusinessException(ErrorCode.BAD_CREDENTIALS, "Invalid username or password");
      } else {
         return this.buildAuthResponse(user);
      }
   }

   public UserProfile me(String username) {
      User user = (User)this.userRepository.findByUsername(username).orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "User not found"));
      return this.toProfile(user);
   }

   private AuthResponse buildAuthResponse(User user) {
      UserDetails userDetails = this.userDetailsService.loadUserByUsername(user.getUsername());
      String token = this.jwtService.generateToken(userDetails, user.getId(), user.getRole().name());
      return new AuthResponse(token, this.toProfile(user));
   }

   private UserProfile toProfile(User user) {
      return new UserProfile(user.getId(), user.getUsername(), user.getEmail(), user.getRole(), user.getDisplayName(), this.loadRoles(user.getId()));
   }

   private List<Role> loadRoles(Long userId) {
      return this.userRoleRepository.findRoleNamesByUserId(userId).stream().sorted().toList();
   }

   private void grantRole(Long userId, Role role) {
      RoleEntity roleEntity = (RoleEntity)this.roleRepository.findByName(role).orElseThrow(() -> new IllegalStateException("Role is not seeded: " + String.valueOf(role)));
      if (!this.userRoleRepository.existsByUserIdAndRoleId(userId, roleEntity.getId())) {
         this.userRoleRepository.save(UserRole.builder().userId(userId).roleId(roleEntity.getId()).grantedBy((Long)null).build());
      }

   }

   @Generated
   public AuthService(final UserRepository userRepository, final PasswordEncoder passwordEncoder, final JwtService jwtService, final CustomUserDetailsService userDetailsService, final RegistrationConflictResolver registrationConflictResolver, final RoleRepository roleRepository, final UserRoleRepository userRoleRepository) {
      this.userRepository = userRepository;
      this.passwordEncoder = passwordEncoder;
      this.jwtService = jwtService;
      this.userDetailsService = userDetailsService;
      this.registrationConflictResolver = registrationConflictResolver;
      this.roleRepository = roleRepository;
      this.userRoleRepository = userRoleRepository;
   }
}
