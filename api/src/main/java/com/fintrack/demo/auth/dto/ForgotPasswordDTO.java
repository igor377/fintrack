package com.fintrack.demo.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record ForgotPasswordDTO (
    @NotBlank(message = "Email is required")
    @Email(message = "Invalid Email")
    String email
) {
    
}
