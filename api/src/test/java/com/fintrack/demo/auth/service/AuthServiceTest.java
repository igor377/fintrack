package com.fintrack.demo.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;

import com.fintrack.demo.auth.dto.LoginResponseDTO;
import com.fintrack.demo.shared.exception.UnauthorizedException;
import com.fintrack.demo.user.entity.User;

/** AuthService.refreshToken com os serviços de token simulados. */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String OLD_REFRESH = "refresh-antigo";
    private static final String NEW_REFRESH = "refresh-novo";
    private static final String ACCESS = "access-token";

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private AccessTokenService accessTokenService;

    @Mock
    private RefreshTokenService refreshTokenService;

    @InjectMocks
    private AuthService authService;

    @Test
    void validRefreshTokenReturnsNewTokenPair() {
        User user = new User();
        user.setEmail("maria@example.com");

        when(refreshTokenService.validateRefreshToken(OLD_REFRESH)).thenReturn(user);
        when(accessTokenService.generateToken("maria@example.com", "USER")).thenReturn(ACCESS);
        when(refreshTokenService.generateRefreshToken(user)).thenReturn(NEW_REFRESH);

        LoginResponseDTO response = authService.refreshToken(OLD_REFRESH);

        assertEquals(new LoginResponseDTO(ACCESS, NEW_REFRESH), response);
        verifyNoInteractions(authenticationManager);
    }

    @Test
    void invalidRefreshTokenPropagatesAndIssuesNothing() {
        when(refreshTokenService.validateRefreshToken(OLD_REFRESH))
                .thenThrow(new UnauthorizedException("Invalid refresh token"));

        assertThrows(UnauthorizedException.class, () -> authService.refreshToken(OLD_REFRESH));

        verifyNoInteractions(accessTokenService);
        verify(refreshTokenService, never()).generateRefreshToken(any());
    }

    @Test
    void logoutRevokesTheRefreshTokenOnly() {
        authService.logout(OLD_REFRESH);

        verify(refreshTokenService).revokeTokenByHash(OLD_REFRESH);
        verify(refreshTokenService, never()).validateRefreshToken(any());
        verify(refreshTokenService, never()).generateRefreshToken(any());
        verifyNoInteractions(accessTokenService, authenticationManager);
    }
}
