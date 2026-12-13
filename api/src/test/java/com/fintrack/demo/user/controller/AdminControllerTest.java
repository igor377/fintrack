package com.fintrack.demo.user.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.fintrack.demo.auth.service.AccessTokenService;
import com.fintrack.demo.config.SecurityConfig;
import com.fintrack.demo.user.entity.User;
import com.fintrack.demo.user.entity.UserType;
import com.fintrack.demo.user.repository.UserRepository;
import com.fintrack.demo.user.service.AdminService;

/** Troca de role com a segurança e a validação ativas; só o repositório é simulado. */
@WebMvcTest(AdminController.class)
@Import({ SecurityConfig.class, AdminService.class, AccessTokenService.class })
@TestPropertySource(properties = "jwt.access.token=segredo-apenas-para-testes-123456")
class AdminControllerTest {

    private static final String PATH = "/admin/update-role";
    private static final String ADMIN_EMAIL = "admin@example.com";
    private static final UUID TARGET_ID = UUID.randomUUID();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccessTokenService accessTokenService;

    @MockitoBean
    private UserRepository userRepository;

    private User target;

    @BeforeEach
    void setUp() {
        target = new User();
        target.setId(TARGET_ID);
        target.setName("Maria Silva");
        target.setCpf("52998224725");
        target.setEmail("maria@example.com");
        target.setRole(UserType.USER);
    }

    @Test
    void adminCanPromoteUser() throws Exception {
        when(userRepository.findById(TARGET_ID)).thenReturn(Optional.of(target));

        updateRole(adminToken(), body(TARGET_ID, "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(TARGET_ID.toString()))
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    void withoutTokenReturnsUnauthorized() throws Exception {
        updateRole(null, body(TARGET_ID, "ADMIN")).andExpect(status().isUnauthorized());

        verify(userRepository, never()).findById(any());
    }

    @Test
    void regularUserReturnsForbidden() throws Exception {
        String userToken = accessTokenService.generateToken("joao@example.com", "USER");

        updateRole(userToken, body(TARGET_ID, "ADMIN")).andExpect(status().isForbidden());

        verify(userRepository, never()).findById(any());
    }

    @Test
    void adminCannotChangeOwnRole() throws Exception {
        target.setEmail(ADMIN_EMAIL);
        target.setRole(UserType.ADMIN);
        when(userRepository.findById(TARGET_ID)).thenReturn(Optional.of(target));

        updateRole(adminToken(), body(TARGET_ID, "USER")).andExpect(status().is(422));
    }

    @Test
    void unknownUserReturnsNotFound() throws Exception {
        when(userRepository.findById(TARGET_ID)).thenReturn(Optional.empty());

        updateRole(adminToken(), body(TARGET_ID, "ADMIN")).andExpect(status().isNotFound());
    }

    @Test
    void invalidRoleReturnsBadRequest() throws Exception {
        updateRole(adminToken(), body(TARGET_ID, "SUPER")).andExpect(status().isBadRequest());

        verify(userRepository, never()).findById(any());
    }

    @Test
    void missingFieldsReturnBadRequest() throws Exception {
        updateRole(adminToken(), "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.userId").exists())
                .andExpect(jsonPath("$.errors.newRole").exists());

        verify(userRepository, never()).findById(any());
    }

    private String adminToken() {
        return accessTokenService.generateToken(ADMIN_EMAIL, "ADMIN");
    }

    private static String body(UUID userId, String newRole) {
        return """
                {"userId": "%s", "newRole": "%s"}
                """.formatted(userId, newRole);
    }

    private ResultActions updateRole(String token, String body) throws Exception {
        var request = post(PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        return mockMvc.perform(request);
    }
}
