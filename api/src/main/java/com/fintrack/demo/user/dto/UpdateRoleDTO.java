package com.fintrack.demo.user.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

import com.fintrack.demo.user.entity.UserType;

public record UpdateRoleDTO (
    @NotNull(message = "User id is required")
    UUID userId,

    @NotNull(message = "New role is required")
    UserType newRole
) {

}
