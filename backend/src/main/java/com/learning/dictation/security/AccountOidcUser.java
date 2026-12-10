package com.learning.dictation.security;

import java.util.Collection;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;

public class AccountOidcUser extends DefaultOidcUser implements AccountPrincipal {
    private static final long serialVersionUID = 1L;
    private final String accountId;

    public AccountOidcUser(Collection<? extends GrantedAuthority> authorities, OidcIdToken idToken,
                           OidcUserInfo userInfo, String accountId) {
        super(authorities, idToken, userInfo, "sub");
        this.accountId = accountId;
    }

    @Override
    public String accountId() { return accountId; }

    @Override
    public boolean equals(Object other) { return super.equals(other); }

    @Override
    public int hashCode() { return super.hashCode(); }
}
