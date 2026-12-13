package com.fintrack.demo.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record RefreshTokenDTO(
    @NotBlank(message = "Refresh token is required")
    String refreshToken
) {

}
