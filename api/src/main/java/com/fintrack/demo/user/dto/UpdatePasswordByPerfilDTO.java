package com.fintrack.demo.user.dto;

import java.nio.charset.StandardCharsets;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdatePasswordByPerfilDTO(
    @NotBlank
    String currentPassword,
    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
    @Pattern(regexp = ".*[a-z].*", message = "Password must contain a lowercase letter")
    @Pattern(regexp = ".*[A-Z].*", message = "Password must contain an uppercase letter")
    @Pattern(regexp = ".*[0-9].*", message = "Password must contain a number")
    @Pattern(regexp = ".*[^\\p{L}\\p{N}\\s].*", message = "Password must contain a symbol")
    String newPassword,
    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
    @Pattern(regexp = ".*[a-z].*", message = "Password must contain a lowercase letter")
    @Pattern(regexp = ".*[A-Z].*", message = "Password must contain an uppercase letter")
    @Pattern(regexp = ".*[0-9].*", message = "Password must contain a number")
    @Pattern(regexp = ".*[^\\p{L}\\p{N}\\s].*", message = "Password must contain a symbol")
    String confirmPassword
) {
    @AssertTrue(message = "Password is too long (accented characters and emojis take more space)")
    public boolean isPasswordWithinBcryptLimit() {
        return newPassword == null
            || newPassword.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}
