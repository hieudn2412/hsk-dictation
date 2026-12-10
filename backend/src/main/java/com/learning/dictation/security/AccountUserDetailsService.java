package com.learning.dictation.security;

import com.learning.dictation.repository.UserAccountRepository;
import com.learning.dictation.service.AccountService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AccountUserDetailsService implements UserDetailsService {
    private final UserAccountRepository users;

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) {
        // Google-only accounts (no password) fail like unknown e-mails; the provider hides the difference.
        return users.findByEmail(AccountService.normalizeEmail(email))
                .filter(account -> account.getPasswordHash() != null)
                .map(account -> new AccountUserDetails(account.getId(), account.getEmail(), account.getPasswordHash()))
                .orElseThrow(() -> new UsernameNotFoundException("Unknown account"));
    }
}
