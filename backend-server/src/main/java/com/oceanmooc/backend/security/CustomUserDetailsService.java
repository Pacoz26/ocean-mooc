package com.oceanmooc.backend.security;

import java.util.List;

import com.oceanmooc.backend.user.Role;
import com.oceanmooc.backend.user.User;
import com.oceanmooc.backend.user.UserRepository;
import com.oceanmooc.backend.user.UserRoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
        return toUserDetails(user);
    }

    private UserDetails toUserDetails(User user) {
        List<String> grantedRoles = userRoleRepository.findRoleNamesByUserId(user.getId())
                .stream()
                .map(Role::name)
                .toList();
        return org.springframework.security.core.userdetails.User.builder()
                .username(user.getUsername())
                .password(user.getPasswordHash())
                .roles(grantedRoles.toArray(String[]::new))
                .disabled(!user.isEnabled())
                .build();
    }
}
