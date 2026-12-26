package com.oceanmooc.backend.auth.dto;

import com.oceanmooc.backend.common.validation.Utf8ByteLength;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(@NotBlank(
   message = "Username is required"
) String username, @Utf8ByteLength(max = 72,message = "Password must be at most 72 bytes in UTF-8") @NotBlank(
   message = "Password is required"
) String password) {
}
