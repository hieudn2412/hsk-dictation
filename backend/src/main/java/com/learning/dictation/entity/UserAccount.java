package com.learning.dictation.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "user_account")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserAccount {
    @Id
    private String id;
    /** Lower-case, trimmed; unique across local and Google sign-ins. */
    @Column(nullable = false, unique = true, length = 254)
    private String email;
    /** Null when the account can only sign in with Google. */
    @Column(length = 100)
    private String passwordHash;
    @Column(length = 60)
    private String displayName;
    /** True only once Google has proven ownership of the address (no e-mail verification flow yet). */
    private boolean emailVerified;
    @Column(nullable = false)
    private Instant createdAt;

    private UserAccount(String email, String passwordHash, String displayName, boolean emailVerified) {
        this.id = UUID.randomUUID().toString();
        this.email = email;
        this.passwordHash = passwordHash;
        this.displayName = displayName;
        this.emailVerified = emailVerified;
        this.createdAt = Instant.now();
    }

    public static UserAccount local(String email, String passwordHash, String displayName) {
        return new UserAccount(email, passwordHash, displayName, false);
    }

    public static UserAccount google(String email, String displayName) {
        return new UserAccount(email, null, displayName, true);
    }

    /**
     * Google has proven the address belongs to the person signing in. A password set on an unverified
     * account may belong to someone else who registered the address first, so it is revoked.
     */
    public void verifyEmailAndRevokeUnverifiedPassword() {
        if (!emailVerified) {
            passwordHash = null;
            emailVerified = true;
        }
    }
}
