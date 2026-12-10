package com.learning.dictation.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.DeferredCsrfToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Issues the readable XSRF-TOKEN cookie on every response for a client that does not yet carry it, so the SPA
 * always has a token to echo in the X-XSRF-TOKEN header on its first state-changing call.
 *
 * <p>Spring Security renders the CSRF cookie lazily (only when the token is read), which is not deterministic
 * across requests that share one context. This filter instead writes the cookie eagerly and directly through
 * the plain {@link CookieCsrfTokenRepository}: when the incoming request has no XSRF-TOKEN cookie, it saves the
 * request's canonical token so {@code saveToken} runs unconditionally. The token comes from the request's
 * {@link DeferredCsrfToken}, the same value {@code CsrfFilter} validates against, so the cookie and the expected
 * header stay in step.
 */
public final class CsrfCookieFilter extends OncePerRequestFilter {
    private final CsrfTokenRepository repository;

    public CsrfCookieFilter(CsrfTokenRepository repository) {
        this.repository = repository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (repository.loadToken(request) == null) {
            DeferredCsrfToken deferred =
                    (DeferredCsrfToken) request.getAttribute(DeferredCsrfToken.class.getName());
            if (deferred != null) {
                CsrfToken token = deferred.get();
                if (token != null) {
                    repository.saveToken(token, request, response);
                }
            }
        }
        chain.doFilter(request, response);
    }
}
