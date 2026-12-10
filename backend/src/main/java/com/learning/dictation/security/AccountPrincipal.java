package com.learning.dictation.security;

import org.springframework.security.core.Authentication;

/** Implemented by both sign-in principals (e-mail/password and Google) so callers get one user id. */
public interface AccountPrincipal {
    String accountId();

    /** The signed-in account id, or null for guests and anonymous requests. */
    static String idOf(Authentication authentication) {
        return authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof AccountPrincipal principal ? principal.accountId() : null;
    }
}
