package com.fintrack.demo.auth.dto;

public record LoginResponseDTO(
    String acessToken,
    String refreshToken
) {
}
