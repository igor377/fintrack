package com.fintrack.demo.auth.entity;

import java.time.OffsetDateTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import com.fintrack.demo.user.entity.User;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "refresh_tokens")
@Getter 
@Setter 
@NoArgsConstructor 
@AllArgsConstructor 
public class RefreshToken {
    
    @Id 
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column (nullable = false, unique = true, name = "token_hash")
    private String tokenHash;

    @ManyToOne (fetch = FetchType.LAZY, optional = false)
    @JoinColumn (name = "user_id", nullable = false)
    private User user;

    @Column (nullable = false, name = "expires_at")
    private OffsetDateTime expiresAt;

    @Column (nullable = true, name = "revoked_at")
    private OffsetDateTime revokedAt;

    @Column (nullable = false, name = "created_at", updatable = false)
    @CreationTimestamp  
    private OffsetDateTime createdAt;
}
