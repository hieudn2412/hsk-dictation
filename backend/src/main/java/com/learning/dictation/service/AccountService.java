package com.learning.dictation.service;

import com.learning.dictation.dto.response.UserResponse;
import java.util.Optional;

public interface AccountService {
    /** Creates an e-mail/password account. Throws EmailAlreadyUsedException or InvalidRegistrationException. */
    UserResponse register(String email, String password, String displayName);

    /**
     * Finds or creates the account for a Google sign-in. An unknown Google subject is linked automatically to an
     * existing account with the same verified address; unverified Google addresses are rejected.
     */
    UserResponse signInWithGoogle(String subject, String email, boolean emailVerified, String name);

    Optional<UserResponse> find(String userId);

    /** BCrypt only uses the first 72 bytes; longer passwords are refused rather than silently truncated. */
    static boolean passwordFits(String password) {
        return password != null && password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 72;
    }

    static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(java.util.Locale.ROOT);
    }
}
