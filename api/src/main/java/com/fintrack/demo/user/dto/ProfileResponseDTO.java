package com.fintrack.demo.user.dto;

import com.fintrack.demo.user.entity.UserType;

/** Dados do próprio usuário; o CPF sai mascarado. */
public record ProfileResponseDTO(
    String name,
    String email,
    UserType role,
    String cpf
) {
}
