package com.learning.dictation.service.impl;

import com.learning.dictation.dto.response.UserResponse;
import com.learning.dictation.entity.UserAccount;
import com.learning.dictation.entity.UserIdentity;
import com.learning.dictation.exception.EmailAlreadyUsedException;
import com.learning.dictation.exception.GoogleAccountRejectedException;
import com.learning.dictation.exception.InvalidRegistrationException;
import com.learning.dictation.repository.UserAccountRepository;
import com.learning.dictation.repository.UserIdentityRepository;
import com.learning.dictation.service.AccountService;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AccountServiceImpl implements AccountService {
    static final String GOOGLE = "google";

    private final UserAccountRepository users;
    private final UserIdentityRepository identities;
    private final PasswordEncoder passwords;

    @Override
    @Transactional
    public UserResponse register(String email, String password, String displayName) {
        String normalized = AccountService.normalizeEmail(email);
        if (!AccountService.passwordFits(password)) {
            throw new InvalidRegistrationException("Mật khẩu quá dài (tối đa 72 byte)");
        }
        if (users.existsByEmail(normalized)) {
            throw new EmailAlreadyUsedException();
        }
        try {
            UserAccount account = users.saveAndFlush(UserAccount.local(normalized, passwords.encode(password),
                    displayNameOrDefault(displayName, normalized)));
            return toResponse(account);
        } catch (DataIntegrityViolationException raced) {
            throw new EmailAlreadyUsedException();
        }
    }

    @Override
    @Transactional
    public UserResponse signInWithGoogle(String subject, String email, boolean emailVerified, String name) {
        if (subject == null || subject.isBlank()) {
            throw new GoogleAccountRejectedException("Google không trả về mã tài khoản");
        }
        Optional<UserIdentity> linked = identities.findByProviderAndSubject(GOOGLE, subject);
        if (linked.isPresent()) {
            return toResponse(users.findById(linked.get().getUserId())
                    .orElseThrow(() -> new GoogleAccountRejectedException("Tài khoản liên kết không còn tồn tại")));
        }
        String normalized = AccountService.normalizeEmail(email);
        if (!emailVerified || normalized.isEmpty()) {
            throw new GoogleAccountRejectedException("Email Google chưa được xác minh");
        }
        UserAccount account = users.findByEmail(normalized)
                .map(existing -> {
                    existing.verifyEmailAndRevokeUnverifiedPassword();
                    return existing;
                })
                .orElseGet(() -> users.save(UserAccount.google(normalized, displayNameOrDefault(name, normalized))));
        identities.save(new UserIdentity(account.getId(), GOOGLE, subject));
        return toResponse(account);
    }

    @Override
    public Optional<UserResponse> find(String userId) {
        return userId == null ? Optional.empty() : users.findById(userId).map(this::toResponse);
    }

    private UserResponse toResponse(UserAccount account) {
        boolean google = identities.findByUserId(account.getId()).stream()
                .anyMatch(identity -> GOOGLE.equals(identity.getProvider()));
        return new UserResponse(account.getId(), account.getEmail(), account.getDisplayName(),
                account.getPasswordHash() != null, google);
    }

    private static String displayNameOrDefault(String name, String email) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) trimmed = email.substring(0, Math.max(0, email.indexOf('@')));
        if (trimmed.isEmpty()) trimmed = email;
        return trimmed.length() > 60 ? trimmed.substring(0, 60) : trimmed;
    }
}
