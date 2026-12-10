package com.learning.dictation.security;

import com.learning.dictation.dto.response.UserResponse;
import com.learning.dictation.service.AccountService;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

/** Maps a verified Google identity onto a local account (finding, linking or creating it). */
public class GoogleOidcUserService extends OidcUserService {
    private final AccountService accounts;

    public GoogleOidcUserService(AccountService accounts) {
        this.accounts = accounts;
    }

    @Override
    public OidcUser loadUser(OidcUserRequest request) {
        OidcUser google = super.loadUser(request);
        try {
            UserResponse account = accounts.signInWithGoogle(google.getSubject(), google.getEmail(),
                    Boolean.TRUE.equals(google.getEmailVerified()), google.getFullName());
            return new AccountOidcUser(google.getAuthorities(), google.getIdToken(), google.getUserInfo(), account.getId());
        } catch (RuntimeException failure) {
            throw new OAuth2AuthenticationException(new OAuth2Error("account_link_failed"), failure.getMessage(), failure);
        }
    }
}
