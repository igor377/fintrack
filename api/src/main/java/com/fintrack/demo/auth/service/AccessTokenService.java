package com.fintrack.demo.auth.service;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;

@Service 
public class AccessTokenService {
    
    @Value("${jwt.access.token}")
    private String accessTokenSecret;

    public String generateToken(String email, String role) {
        try {
            Algorithm algorithm = Algorithm.HMAC256(accessTokenSecret);
            return JWT.create()
                .withIssuer("fintrack")
                .withSubject(email)
                .withClaim("role", role)
                .withExpiresAt(generateExpirationDate())
                .sign(algorithm);
        } catch (Exception e) {
            throw new RuntimeException("Error generating JWT token", e);
        }
    }

    public Optional<DecodedJWT> validateToken(String token) {
        try {
            Algorithm algorithm = Algorithm.HMAC256(accessTokenSecret);
            return Optional.of(JWT.require(algorithm)
                    .withIssuer("fintrack")
                    .build()
                    .verify(token));
        } catch (JWTVerificationException e) {
            return Optional.empty();
        }
    }

    public Instant generateExpirationDate() {
        return Instant.now().plus(Duration.ofMinutes(10));
    }
}
