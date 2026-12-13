package com.fintrack.demo.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Só o nome é editável pelo perfil; outros campos enviados no corpo são ignorados. */
public record UpdateProfileDTO(
    @NotBlank(message = "Name is required")
    @Size(max = 100, message = "Name must be less than 100 characters")
    String name
) {
}
