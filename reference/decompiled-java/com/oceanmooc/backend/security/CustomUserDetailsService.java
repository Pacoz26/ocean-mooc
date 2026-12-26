package com.oceanmooc.backend.security;

import com.oceanmooc.backend.user.User;
import com.oceanmooc.backend.user.UserRepository;
import com.oceanmooc.backend.user.UserRoleRepository;
import java.util.List;
import lombok.Generated;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class CustomUserDetailsService implements UserDetailsService {
   private final UserRepository userRepository;
   private final UserRoleRepository userRoleRepository;

   public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
      User user = (User)this.userRepository.findByUsername(username).orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
      return this.toUserDetails(user);
   }

   private UserDetails toUserDetails(User user) {
      List<String> grantedRoles = this.userRoleRepository.findRoleNamesByUserId(user.getId()).stream().map(Enum::name).toList();
      return org.springframework.security.core.userdetails.User.builder().username(user.getUsername()).password(user.getPasswordHash()).roles((String[])grantedRoles.toArray((x$0) -> new String[x$0])).disabled(!user.isEnabled()).build();
   }

   @Generated
   public CustomUserDetailsService(final UserRepository userRepository, final UserRoleRepository userRoleRepository) {
      this.userRepository = userRepository;
      this.userRoleRepository = userRoleRepository;
   }
}
