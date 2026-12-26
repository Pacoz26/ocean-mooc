package com.oceanmooc.backend.auth;

import com.oceanmooc.backend.auth.dto.AuthResponse;
import com.oceanmooc.backend.auth.dto.LoginRequest;
import com.oceanmooc.backend.auth.dto.RegisterRequest;
import com.oceanmooc.backend.auth.dto.UserProfile;
import com.oceanmooc.backend.common.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public ApiResponse<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.ok(authService.register(request));
    }

    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(authService.login(request));
    }

    @GetMapping("/me")
    public ApiResponse<UserProfile> me(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        return ApiResponse.ok(authService.me(userDetails.getUsername()));
    }
}
