package com.fintrack.demo.auth.repository;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.fintrack.demo.auth.entity.PasswordResetToken;

@Repository
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, UUID> {
    
    @Query("""
        SELECT t FROM PasswordResetToken t
        WHERE t.tokenHash = :tokenHash
        AND t.expiresAt > :now
        AND t.usedAt IS NULL 
        """)
    Optional<PasswordResetToken> findValidToken(String tokenHash, OffsetDateTime now);

    @Transactional
    @Modifying
    @Query("""
        UPDATE PasswordResetToken t
        SET t.usedAt = :now
        WHERE t.user.id = :userId
        AND t.usedAt IS NULL
        """)
    void invalidateTokens(UUID userId, OffsetDateTime now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT t FROM PasswordResetToken t
        JOIN FETCH t.user
        WHERE t.tokenHash = :tokenHash
        """)
    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

}
