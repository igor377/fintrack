package com.fintrack.demo.user.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.fintrack.demo.shared.exception.BusinessRuleException;
import com.fintrack.demo.shared.exception.ResourceNotFoundException;
import com.fintrack.demo.user.dto.UpdateRoleDTO;
import com.fintrack.demo.user.dto.UserResponseDTO;
import com.fintrack.demo.user.entity.User;
import com.fintrack.demo.user.entity.UserType;
import com.fintrack.demo.user.repository.UserRepository;

/** AdminService.updateUserRole com o repositório simulado. */
@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

    private static final String ADMIN_EMAIL = "admin@example.com";
    private static final UUID TARGET_ID = UUID.randomUUID();

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private AdminService adminService;

    private User target;

    @BeforeEach
    void setUp() {
        target = new User();
        target.setId(TARGET_ID);
        target.setName("Maria Silva");
        target.setEmail("maria@example.com");
        target.setRole(UserType.USER);
    }

    @Test
    void changesTheRoleOfTheTargetUser() {
        when(userRepository.findById(TARGET_ID)).thenReturn(Optional.of(target));

        adminService.updateUserRole(ADMIN_EMAIL, new UpdateRoleDTO(TARGET_ID, UserType.ADMIN));

        assertEquals(UserType.ADMIN, target.getRole());
    }

    @Test
    void responseHasTheNewRole() {
        when(userRepository.findById(TARGET_ID)).thenReturn(Optional.of(target));

        UserResponseDTO response = adminService.updateUserRole(ADMIN_EMAIL, new UpdateRoleDTO(TARGET_ID, UserType.ADMIN));

        assertEquals(TARGET_ID, response.id());
        assertEquals(UserType.ADMIN, response.role());
    }

    @Test
    void adminCannotChangeOwnRole() {
        target.setEmail(ADMIN_EMAIL);
        target.setRole(UserType.ADMIN);
        when(userRepository.findById(TARGET_ID)).thenReturn(Optional.of(target));

        assertThrows(BusinessRuleException.class,
                () -> adminService.updateUserRole(ADMIN_EMAIL, new UpdateRoleDTO(TARGET_ID, UserType.USER)));

        assertEquals(UserType.ADMIN, target.getRole());
    }

    @Test
    void unknownUserThrowsNotFound() {
        when(userRepository.findById(TARGET_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> adminService.updateUserRole(ADMIN_EMAIL, new UpdateRoleDTO(TARGET_ID, UserType.ADMIN)));
    }
}
