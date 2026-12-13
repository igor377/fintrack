package com.fintrack.demo.auth.repository;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.fintrack.demo.auth.entity.RefreshToken;

@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    // o usuário vem junto: as revogações limpam o contexto e um proxy lazy não carregaria depois
    @EntityGraph(attributePaths = "user")
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Modifying(clearAutomatically = true)
    @Query("""
        update RefreshToken r
        set r.revokedAt = :now
        where r.user.id = :userId and
        r.revokedAt is null and
        r.expiresAt > :now
        """)
    void revokeAllActiveTokensForUser(UUID userId, OffsetDateTime now);
    

    @Modifying(clearAutomatically = true)
    @Query("""
        update RefreshToken r
        set r.revokedAt = :now
        where r.tokenHash = :tokenHash and
        r.revokedAt is null and
        r.expiresAt > :now
        """)
    void revokeTokenByHash(String tokenHash, OffsetDateTime now);

}
