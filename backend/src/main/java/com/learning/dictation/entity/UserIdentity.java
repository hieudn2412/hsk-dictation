package com.learning.dictation.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** An external sign-in (Google) linked to a {@link UserAccount} by the provider's stable subject id. */
@Entity
@Table(name = "user_identity", uniqueConstraints = @UniqueConstraint(columnNames = {"provider", "subject"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserIdentity {
    @Id
    private String id;
    @Column(nullable = false)
    private String userId;
    @Column(nullable = false, length = 32)
    private String provider;
    @Column(nullable = false)
    private String subject;
    @Column(nullable = false)
    private Instant createdAt;

    public UserIdentity(String userId, String provider, String subject) {
        this.id = UUID.randomUUID().toString();
        this.userId = userId;
        this.provider = provider;
        this.subject = subject;
        this.createdAt = Instant.now();
    }
}
