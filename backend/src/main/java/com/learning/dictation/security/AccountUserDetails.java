package com.learning.dictation.security;

import java.util.List;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

public class AccountUserDetails extends User implements AccountPrincipal {
    private static final long serialVersionUID = 1L;
    private final String accountId;

    public AccountUserDetails(String accountId, String email, String passwordHash) {
        super(email, passwordHash, List.of(new SimpleGrantedAuthority("ROLE_USER")));
        this.accountId = accountId;
    }

    @Override
    public String accountId() { return accountId; }

    @Override
    public boolean equals(Object other) { return super.equals(other); }

    @Override
    public int hashCode() { return super.hashCode(); }
}
