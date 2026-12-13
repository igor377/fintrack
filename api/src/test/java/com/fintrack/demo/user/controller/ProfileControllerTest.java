package com.fintrack.demo.user.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Optional;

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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.fintrack.demo.auth.service.AccessTokenService;
import com.fintrack.demo.config.ClockConfig;
import com.fintrack.demo.config.SecurityConfig;
import com.fintrack.demo.user.entity.User;
import com.fintrack.demo.user.entity.UserType;
import com.fintrack.demo.user.repository.UserRepository;
import com.fintrack.demo.user.service.UserService;

/** Perfil com a segurança e a validação ativas; só o repositório é simulado. */
@WebMvcTest(ProfileController.class)
@Import({ SecurityConfig.class, UserService.class, AccessTokenService.class, ClockConfig.class })
@TestPropertySource(properties = "jwt.access.token=segredo-apenas-para-testes-123456")
class ProfileControllerTest {

    private static final String EMAIL = "maria@example.com";
    private static final String CPF = "12345678909";
    private static final String HASH = "hash-da-senha";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccessTokenService accessTokenService;

    @MockitoBean
    private UserRepository userRepository;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setName("Maria Silva");
        user.setEmail(EMAIL);
        user.setCpf(CPF);
        user.setPassword(HASH);

        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(userRepository.findByEmailForUpdate(EMAIL)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);
    }

    @Test
    void returnsTheLoggedUserWithMaskedCpfAndNoPassword() throws Exception {
        authenticated(get("/usuarios/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Maria Silva"))
                .andExpect(jsonPath("$.email").value(EMAIL))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.cpf").value("***.456.789-**"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void updatesOnlyTheName() throws Exception {
        update("""
                {"name": "Maria Souza", "email": "outra@example.com", "cpf": "52998224725",
                 "role": "ADMIN", "password": "Nova@12345"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Maria Souza"))
                .andExpect(jsonPath("$.email").value(EMAIL))
                .andExpect(jsonPath("$.cpf").value("***.456.789-**"))
                .andExpect(jsonPath("$.password").doesNotExist());

        assertEquals("Maria Souza", user.getName());
        assertEquals(EMAIL, user.getEmail());
        assertEquals(CPF, user.getCpf());
        assertEquals(UserType.USER, user.getRole());
        assertEquals(HASH, user.getPassword());
        verify(userRepository).save(user);
    }

    @Test
    void blankNameReturnsBadRequest() throws Exception {
        update("""
                {"name": "  "}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists());

        verify(userRepository, never()).save(any());
    }

    @Test
    void nameLongerThanColumnReturnsBadRequest() throws Exception {
        update("""
                {"name": "%s"}
                """.formatted("a".repeat(101)))
                .andExpect(status().isBadRequest());

        verify(userRepository, never()).save(any());
    }

    @Test
    void withoutTokenReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/usuarios/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/usuarios/me")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "Outra Pessoa"}
                        """))
                .andExpect(status().isUnauthorized());

        verify(userRepository, never()).save(any());
    }

    private ResultActions update(String body) throws Exception {
        return authenticated(put("/usuarios/me")
                .contentType(MediaType.APPLICATION_JSON)
                .characterEncoding("UTF-8")
                .content(body));
    }

    private ResultActions authenticated(MockHttpServletRequestBuilder request) throws Exception {
        String token = accessTokenService.generateToken(EMAIL, "USER");
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }
}
